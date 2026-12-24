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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MemberPageControllerTest {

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

    @Test
    void memberListSupportsSearchAndPagination() throws Exception {
        for (int i = 1; i <= 6; i++) {
            memberService.createMember("分页会员" + i, "1380013801" + i, "男", "");
        }

        mockMvc.perform(get("/members"))
                .andExpect(status().isOk())
                .andExpect(view().name("members/list"))
                .andExpect(content().string(containsString("共 6 位会员")))
                .andExpect(content().string(containsString("分页会员6")))
                .andExpect(content().string(not(containsString("分页会员1</a>"))))
                .andExpect(model().attribute("totalPages", 2));

        mockMvc.perform(get("/members").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("分页会员1")))
                .andExpect(content().string(not(containsString("分页会员6"))));

        mockMvc.perform(get("/members").param("keyword", "13800138016"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("分页会员6")))
                .andExpect(model().attribute("totalItems", 1));

        mockMvc.perform(get("/members").param("keyword", "查无此人"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("没有找到匹配的会员")));
    }

    @Test
    void memberFormShowsBackendValidationMessages() throws Exception {
        MockHttpSession session = new MockHttpSession();
        MvcResult formResult = mockMvc.perform(get("/members/new").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String token = (String) formResult.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/members").session(session)
                        .param("name", "   ")
                        .param("phone", "13800138050")
                        .param("gender", "男")
                        .param("note", "")
                        .param("formToken", token))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andExpect(content().string(containsString("请填写会员姓名")));

        mockMvc.perform(post("/members").session(session)
                        .param("name", "手机号格式测试")
                        .param("phone", "12345")
                        .param("gender", "男")
                        .param("note", "")
                        .param("formToken", token))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andExpect(content().string(containsString("请输入有效的11位手机号")));

        mockMvc.perform(get("/members/999999").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members"));
    }

    @Test
    void memberFormCreatesAndRejectsDuplicatePhoneAndRepeatSubmit() throws Exception {
        MockHttpSession session = new MockHttpSession();

        MvcResult formResult = mockMvc.perform(get("/members/new").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andReturn();
        String token = (String) formResult.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/members").session(session)
                        .param("name", "页面测试会员")
                        .param("phone", "13800138020")
                        .param("gender", "男")
                        .param("note", "第一次登记")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/members/*"));

        Member created = memberService.searchMembers("13800138020").get(0);
        assertThat(created.getName()).isEqualTo("页面测试会员");
        assertThat(created.getPhone()).isEqualTo("13800138020");
        assertThat(created.getNote()).isEqualTo("第一次登记");

        // 同一个令牌再次提交，不重复创建会员
        mockMvc.perform(post("/members").session(session)
                        .param("name", "重复提交会员")
                        .param("phone", "13800138021")
                        .param("gender", "女")
                        .param("note", "")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members"));
        assertThat(memberService.searchMembers("13800138021")).isEmpty();

        // 换一个新令牌，提交已登记的手机号
        MvcResult secondForm = mockMvc.perform(get("/members/new").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String secondToken = (String) secondForm.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/members").session(session)
                        .param("name", "重复手机号会员")
                        .param("phone", "13800138020")
                        .param("gender", "女")
                        .param("note", "")
                        .param("formToken", secondToken))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andExpect(content().string(containsString("该手机号已经登记")));
        assertThat(memberService.searchMembers("13800138020")).hasSize(1);
    }

    @Test
    void memberFormEditsAndRejectsDuplicatePhone() throws Exception {
        Member first = memberService.createMember("修改前会员", "13800138030", "男", "旧备注");
        memberService.createMember("另一位会员", "13800138031", "女", "");
        MockHttpSession session = new MockHttpSession();

        MvcResult editResult = mockMvc.perform(get("/members/" + first.getId() + "/edit").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andExpect(content().string(containsString("修改会员资料")))
                .andReturn();
        String token = (String) editResult.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/members/" + first.getId()).session(session)
                        .param("name", "修改后会员")
                        .param("phone", "13800138030")
                        .param("gender", "女")
                        .param("note", "新备注")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members/" + first.getId()));

        Member updated = memberService.getMember(first.getId());
        assertThat(updated.getName()).isEqualTo("修改后会员");
        assertThat(updated.getGender()).isEqualTo("女");
        assertThat(updated.getNote()).isEqualTo("新备注");
        assertThat(updated.getMemberNumber()).isEqualTo(first.getMemberNumber());

        MvcResult secondEdit = mockMvc.perform(get("/members/" + first.getId() + "/edit").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String secondToken = (String) secondEdit.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/members/" + first.getId()).session(session)
                        .param("name", "修改后会员")
                        .param("phone", "13800138031")
                        .param("gender", "女")
                        .param("note", "新备注")
                        .param("formToken", secondToken))
                .andExpect(status().isOk())
                .andExpect(view().name("members/form"))
                .andExpect(content().string(containsString("该手机号已经登记")));
        assertThat(memberService.getMember(first.getId()).getPhone()).isEqualTo("13800138030");
    }

    @Test
    void memberDetailShowsCardsAndCheckInsAndToggleStopsAndRestores() throws Exception {
        Member member = memberService.createMember("详情测试会员", "13800138040", "男", "详情备注");
        CardType cardType = cardTypeService.listActive().get(0);
        MemberCard card = memberCardService.purchase(member.getId(), cardType.getId(),
                BusinessTime.today(), null, "现金", "详情测试办卡", "detail-card-1", false);
        checkInService.checkIn(card.getId(), "detail-check-1");
        MockHttpSession session = new MockHttpSession();

        MvcResult detailResult = mockMvc.perform(get("/members/" + member.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("members/detail"))
                .andExpect(content().string(containsString("详情测试会员")))
                .andExpect(content().string(containsString(card.getCardNumber())))
                .andExpect(content().string(containsString(cardType.getName())))
                .andExpect(content().string(containsString("打卡记录")))
                .andExpect(content().string(containsString("停用会员")))
                .andExpect(model().attributeExists("cards", "checkIns", "cardMap"))
                .andReturn();
        String toggleToken = (String) detailResult.getModelAndView().getModel().get("toggleToken");

        mockMvc.perform(post("/members/" + member.getId() + "/toggle").session(session)
                        .param("formToken", toggleToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members/" + member.getId()));
        assertThat(memberService.getMember(member.getId()).getActive()).isFalse();

        // 重复提交同一个停用表单，不会再次切换状态
        mockMvc.perform(post("/members/" + member.getId() + "/toggle").session(session)
                        .param("formToken", toggleToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members/" + member.getId()));
        assertThat(memberService.getMember(member.getId()).getActive()).isFalse();

        MvcResult disabledDetail = mockMvc.perform(get("/members/" + member.getId()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("恢复会员")))
                .andReturn();
        String restoreToken = (String) disabledDetail.getModelAndView().getModel().get("toggleToken");

        mockMvc.perform(post("/members/" + member.getId() + "/toggle").session(session)
                        .param("formToken", restoreToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/members/" + member.getId()));
        assertThat(memberService.getMember(member.getId()).getActive()).isTrue();
    }
}