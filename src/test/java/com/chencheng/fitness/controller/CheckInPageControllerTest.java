package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.support.BusinessTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CheckInPageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberService memberService;

    @Autowired
    private CardTypeService cardTypeService;

    @Autowired
    private MemberCardService memberCardService;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void checkInPageSearchesSelectsCardAndBlocksRepeatSubmitAndSameDay() throws Exception {
        Member member = memberService.createMember("打卡页面会员", "13800138030", "男", "");
        CardType countType = cardTypeService.createCardType("页面打卡次卡", "次卡", "99.00", 365, 10);
        CardType durationType = cardTypeService.createCardType("页面打卡月卡", "期限卡", "199.00", 30, null);
        MemberCard countCard = memberCardService.purchase(
                member.getId(), countType.getId(), null, null, "现金", "", "page-check-buy-1", false);
        MemberCard durationCard = memberCardService.purchase(
                member.getId(), durationType.getId(), null, null, "现金", "", "page-check-buy-2", false);

        mockMvc.perform(get("/check-in"))
                .andExpect(status().isOk())
                .andExpect(view().name("check-in/index"))
                .andExpect(content().string(containsString("输入手机号或会员编号")));

        mockMvc.perform(get("/check-in").param("keyword", "13999999999"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("没有找到该会员")));

        // 支持按会员编号查询，展示姓名、卡种、有效期和剩余次数
        mockMvc.perform(get("/check-in").param("keyword", member.getMemberNumber()))
                .andExpect(status().isOk())
                .andExpect(view().name("check-in/index"))
                .andExpect(content().string(containsString("打卡页面会员")))
                .andExpect(content().string(containsString(countCard.getCardNumber())))
                .andExpect(content().string(containsString(durationCard.getCardNumber())))
                .andExpect(content().string(containsString("页面打卡次卡")))
                .andExpect(content().string(containsString("10 / 10 次")))
                .andExpect(content().string(containsString("可打卡")));

        MockHttpSession session = new MockHttpSession();
        MvcResult page = mockMvc.perform(get("/check-in").param("keyword", member.getPhone()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(member.getPhone())))
                .andReturn();
        String token = (String) page.getModelAndView().getModel().get("formToken");

        // 明确选择次卡打卡
        mockMvc.perform(post("/check-in").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardId", countCard.getId().toString())
                        .param("keyword", member.getPhone())
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/check-in?keyword=" + member.getPhone()))
                .andExpect(flash().attribute("resultName", "打卡页面会员"))
                .andExpect(flash().attribute("resultRemaining", "9 次"))
                .andExpect(flash().attribute("resultTime", containsString(":")));

        assertThat(memberCardService.getCard(countCard.getId()).getRemainingUses()).isEqualTo(9);
        assertThat(memberCardService.getCard(durationCard.getId()).getStatus()).isEqualTo("正常");
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);

        // 重复点击同一个表单令牌：被拦截，不再扣次
        mockMvc.perform(post("/check-in").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardId", countCard.getId().toString())
                        .param("keyword", member.getPhone())
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/check-in?keyword=" + member.getPhone()))
                .andExpect(flash().attribute("error", containsString("请勿重复提交打卡")));
        assertThat(memberCardService.getCard(countCard.getId()).getRemainingUses()).isEqualTo(9);
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);

        // 重新打开打卡页：显示今日已打卡，不能再次确认
        MvcResult afterPage = mockMvc.perform(get("/check-in").param("keyword", member.getPhone()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("今天已经成功打卡")))
                .andReturn();
        String newToken = (String) afterPage.getModelAndView().getModel().get("formToken");

        // 新令牌再提交（例如从另一个页面提交）：后端按同一天重复拦截
        mockMvc.perform(post("/check-in").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardId", countCard.getId().toString())
                        .param("keyword", member.getPhone())
                        .param("formToken", newToken))
                .andExpect(status().isOk())
                .andExpect(view().name("check-in/index"))
                .andExpect(model().attribute("error", containsString("今天已经打过卡")))
                .andExpect(content().string(containsString("今天已经打过卡")));
        assertThat(memberCardService.getCard(countCard.getId()).getRemainingUses()).isEqualTo(9);
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);
    }

    @Test
    void checkInPageHandlesInactiveExpiredZeroCountAndValidation() throws Exception {
        CardType durationType = cardTypeService.createCardType("页面打卡测试月卡", "期限卡", "100.00", 30, null);
        CardType countType = cardTypeService.createCardType("页面打卡测试次卡", "次卡", "50.00", 30, 2);

        // 会员已停用
        Member inactive = memberService.createMember("页面停用会员", "13800138031", "男", "");
        MemberCard inactiveCard = memberCardService.purchase(
                inactive.getId(), durationType.getId(), null, null, "现金", "", "page-inactive-buy", false);
        memberService.toggleActive(inactive.getId());
        MockHttpSession inactiveSession = new MockHttpSession();
        MvcResult inactivePage = mockMvc.perform(get("/check-in")
                        .param("keyword", inactive.getPhone()).session(inactiveSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("该会员已停用，不能打卡")))
                .andReturn();
        String inactiveToken = (String) inactivePage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/check-in").session(inactiveSession)
                        .param("memberId", inactive.getId().toString())
                        .param("cardId", inactiveCard.getId().toString())
                        .param("keyword", inactive.getPhone())
                        .param("formToken", inactiveToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("会员已停用，不能打卡")));
        assertThat(checkInService.listByMember(inactive.getId())).isEmpty();

        // 会员卡已过期
        Member expired = memberService.createMember("页面过期会员", "13800138032", "女", "");
        MemberCard expiredCard = memberCardService.purchase(
                expired.getId(), durationType.getId(), BusinessTime.today().minusDays(40),
                null, "现金", "", "page-expired-buy", false);
        MockHttpSession expiredSession = new MockHttpSession();
        MvcResult expiredPage = mockMvc.perform(get("/check-in")
                        .param("keyword", expired.getPhone()).session(expiredSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("已过期")))
                .andExpect(content().string(containsString("当前没有可用于打卡的会员卡")))
                .andReturn();
        String expiredToken = (String) expiredPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/check-in").session(expiredSession)
                        .param("memberId", expired.getId().toString())
                        .param("cardId", expiredCard.getId().toString())
                        .param("keyword", expired.getPhone())
                        .param("formToken", expiredToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("会员卡已过期")));
        assertThat(checkInService.listByMember(expired.getId())).isEmpty();

        // 次卡剩余次数为 0
        Member zero = memberService.createMember("页面零次会员", "13800138033", "男", "");
        MemberCard zeroCard = memberCardService.purchase(
                zero.getId(), countType.getId(), null, null, "现金", "", "page-zero-buy", false);
        jdbcTemplate.update("UPDATE member_cards SET remaining_uses = 0 WHERE id = ?", zeroCard.getId());
        MockHttpSession zeroSession = new MockHttpSession();
        MvcResult zeroPage = mockMvc.perform(get("/check-in")
                        .param("keyword", zero.getPhone()).session(zeroSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("剩余次数为 0")))
                .andReturn();
        String zeroToken = (String) zeroPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/check-in").session(zeroSession)
                        .param("memberId", zero.getId().toString())
                        .param("cardId", zeroCard.getId().toString())
                        .param("keyword", zero.getPhone())
                        .param("formToken", zeroToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("次卡剩余次数为 0")));
        assertThat(checkInService.listByMember(zero.getId())).isEmpty();
        assertThat(memberCardService.getCard(zeroCard.getId()).getRemainingUses()).isZero();

        // 没有办理会员卡
        Member noCard = memberService.createMember("页面无卡会员", "13800138034", "女", "");
        mockMvc.perform(get("/check-in").param("keyword", noCard.getPhone()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("该会员还没有办理会员卡")));

        // 没选卡提交：后端提示；错误令牌：重复提交提示
        Member valid = memberService.createMember("页面未选卡会员", "13800138035", "男", "");
        memberCardService.purchase(
                valid.getId(), durationType.getId(), null, null, "现金", "", "page-valid-buy", false);
        MockHttpSession validSession = new MockHttpSession();
        MvcResult validPage = mockMvc.perform(get("/check-in")
                        .param("keyword", valid.getPhone()).session(validSession))
                .andExpect(status().isOk())
                .andReturn();
        String validToken = (String) validPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/check-in").session(validSession)
                        .param("memberId", valid.getId().toString())
                        .param("keyword", valid.getPhone())
                        .param("formToken", validToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("请选择本次打卡使用的会员卡")));
        assertThat(checkInService.listByMember(valid.getId())).isEmpty();

        mockMvc.perform(post("/check-in").session(validSession)
                        .param("memberId", valid.getId().toString())
                        .param("keyword", valid.getPhone())
                        .param("formToken", "wrong-token"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/check-in?keyword=" + valid.getPhone()))
                .andExpect(flash().attribute("error", containsString("请勿重复提交打卡")));
        assertThat(checkInService.listByMember(valid.getId())).isEmpty();

        // 页面提交一个不存在的会员 ID：重定向并给出“会员不存在”，不出现技术报错
        MockHttpSession missingSession = new MockHttpSession();
        MvcResult missingPage = mockMvc.perform(get("/check-in")
                        .param("keyword", valid.getPhone()).session(missingSession))
                .andExpect(status().isOk())
                .andReturn();
        String missingToken = (String) missingPage.getModelAndView().getModel().get("formToken");
        Long validCardId = memberCardService.listCardsByMember(valid.getId()).get(0).getId();
        mockMvc.perform(post("/check-in").session(missingSession)
                        .param("memberId", "999999")
                        .param("cardId", validCardId.toString())
                        .param("keyword", valid.getPhone())
                        .param("formToken", missingToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/check-in"))
                .andExpect(flash().attribute("error", containsString("会员不存在")));
    }
}