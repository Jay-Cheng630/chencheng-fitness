package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.service.TransactionService;
import com.chencheng.fitness.support.BusinessTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PurchasePageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberService memberService;

    @Autowired
    private CardTypeService cardTypeService;

    @Autowired
    private MemberCardService memberCardService;

    @Autowired
    private TransactionService transactionService;

    @Test
    void purchasePageSearchSelectCreateAndBlockDuplicateSubmit() throws Exception {
        Member member = memberService.createMember("办卡页面会员", "13800138020", "男", "");
        CardType monthCard = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("月卡")).findFirst().orElseThrow();

        mockMvc.perform(get("/purchase").param("keyword", "办卡页面会员"))
                .andExpect(status().isOk())
                .andExpect(view().name("purchase/index"))
                .andExpect(model().attributeExists("candidates", "cardTypes"))
                .andExpect(content().string(containsString(member.getMemberNumber())));

        MockHttpSession session = new MockHttpSession();
        MvcResult page = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("purchase/index"))
                .andExpect(model().attributeExists("formToken", "selectedMember", "cards", "cardTypes"))
                .andExpect(content().string(containsString("该会员还没有会员卡")))
                .andReturn();
        String token = (String) page.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", monthCard.getId().toString())
                        .param("amountYuan", "199.00")
                        .param("paymentMethod", "现金")
                        .param("note", "页面首次办卡")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/purchase?memberId=*&cardId=*"))
                .andExpect(flash().attribute("message", "办卡成功，会员卡已生成"));

        List<MemberCard> cards = memberCardService.listCardsByMember(member.getId());
        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).getPriceCents()).isEqualTo(19900);
        LocalDate today = BusinessTime.today();
        assertThat(cards.get(0).getStartDate()).isEqualTo(today);
        assertThat(cards.get(0).getEndDate()).isEqualTo(today.plusDays(29));

        // 同一个表单令牌再次提交，不生成第二张卡
        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", monthCard.getId().toString())
                        .param("amountYuan", "199.00")
                        .param("paymentMethod", "现金")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/purchase?memberId=" + member.getId()))
                .andExpect(flash().attribute("error", containsString("请勿重复提交")));
        assertThat(memberCardService.listCardsByMember(member.getId())).hasSize(1);
        assertThat(transactionService.listByMember(member.getId())).hasSize(1);
    }

    @Test
    void purchasePagePriceDifferenceConfirmRenewalAndCountCardRenewal() throws Exception {
        CardType countCard = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("次卡")).findFirst().orElseThrow();
        Member member = memberService.createMember("续费页面会员", "13800138021", "女", "");
        MockHttpSession session = new MockHttpSession();
        MvcResult page = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andReturn();
        String token = (String) page.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", countCard.getId().toString())
                        .param("amountYuan", "280.00")
                        .param("paymentMethod", "微信")
                        .param("formToken", token))
                .andExpect(status().isOk())
                .andExpect(view().name("purchase/index"))
                .andExpect(model().attribute("error", containsString("实收金额与标准价不同")))
                .andExpect(content().string(containsString("实收金额与标准价不同")));
        assertThat(memberCardService.listCardsByMember(member.getId())).isEmpty();

        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", countCard.getId().toString())
                        .param("amountYuan", "280.00")
                        .param("paymentMethod", "微信")
                        .param("note", "优惠办次卡")
                        .param("confirmed", "true")
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/purchase?memberId=*&cardId=*"))
                .andExpect(flash().attribute("message", "办卡成功，会员卡已生成"));
        MemberCard first = memberCardService.listCardsByMember(member.getId()).get(0);
        assertThat(first.getRemainingUses()).isEqualTo(10);

        // 再次进入页面，续费次卡增加剩余次数，消息显示续费成功
        MvcResult renewPage = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("共 1 张")))
                .andReturn();
        String renewToken = (String) renewPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", countCard.getId().toString())
                        .param("amountYuan", "299.00")
                        .param("paymentMethod", "支付宝")
                        .param("formToken", renewToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/purchase?memberId=*&cardId=*"))
                .andExpect(flash().attribute("message", "续费成功，会员卡已更新"));
        List<MemberCard> cards = memberCardService.listCardsByMember(member.getId());
        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).getId()).isEqualTo(first.getId());
        assertThat(cards.get(0).getRemainingUses()).isEqualTo(20);
        List<TransactionRecord> transactions = transactionService.listByMember(member.getId());
        assertThat(transactions).hasSize(2);
        assertThat(transactions).extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "续费");
        assertThat(transactions).anyMatch(item -> item.getAmountCents() == 28000);
    }

    @Test
    void differentCardTypeShowsCardIssuedInsteadOfRenewalMessage() throws Exception {
        CardType monthCard = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("月卡")).findFirst().orElseThrow();
        CardType countCard = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("次卡")).findFirst().orElseThrow();
        Member member = memberService.createMember("多卡种页面会员", "13800138025", "男", "");
        MockHttpSession session = new MockHttpSession();

        MvcResult monthPage = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andReturn();
        String monthToken = (String) monthPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", monthCard.getId().toString())
                        .param("amountYuan", "199.00")
                        .param("paymentMethod", "现金")
                        .param("formToken", monthToken))
                .andExpect(flash().attribute("message", "办卡成功，会员卡已生成"));

        MvcResult countPage = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andReturn();
        String countToken = (String) countPage.getModelAndView().getModel().get("formToken");
        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", countCard.getId().toString())
                        .param("amountYuan", "299.00")
                        .param("paymentMethod", "微信")
                        .param("formToken", countToken))
                .andExpect(flash().attribute("message", "办卡成功，会员卡已生成"));

        assertThat(memberCardService.listCardsByMember(member.getId())).hasSize(2);
        assertThat(transactionService.listByMember(member.getId()))
                .extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "办卡");
    }

    @Test
    void purchasePageShowsInactiveMemberNoticeAndRejectsSubmission() throws Exception {
        Member member = memberService.createMember("停用页面会员", "13800138022", "男", "");
        memberService.toggleActive(member.getId());
        CardType monthCard = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("月卡")).findFirst().orElseThrow();
        MockHttpSession session = new MockHttpSession();
        MvcResult page = mockMvc.perform(get("/purchase").param("memberId", member.getId().toString()).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("该会员已停用")))
                .andReturn();
        String token = (String) page.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/purchase").session(session)
                        .param("memberId", member.getId().toString())
                        .param("cardTypeId", monthCard.getId().toString())
                        .param("amountYuan", "199.00")
                        .param("paymentMethod", "现金")
                        .param("formToken", token))
                .andExpect(status().isOk())
                .andExpect(view().name("purchase/index"))
                .andExpect(model().attribute("error", containsString("会员已停用")));
        assertThat(memberCardService.listCardsByMember(member.getId())).isEmpty();
    }
}