package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TransactionPageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberService memberService;

    @Autowired
    private CardTypeService cardTypeService;

    @Autowired
    private MemberCardService memberCardService;

    @Test
    void recordsPageShowsTransactionsAmountsAndFilters() throws Exception {
        CardType cardType = cardTypeService.createCardType("统计页面卡", "期限卡", "100.00", 30, null);
        Member member = memberService.createMember("记录页面会员", "13800138030", "男", "");
        memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "首次办卡", "record-token-1", false);
        memberCardService.purchase(
                member.getId(), cardType.getId(), null, "90.00", "微信", "优惠续费", "record-token-2", true);

        mockMvc.perform(get("/records/transactions"))
                .andExpect(status().isOk())
                .andExpect(view().name("transactions/list"))
                .andExpect(model().attribute("totalCount", 2))
                .andExpect(model().attribute("issueCount", 1))
                .andExpect(model().attribute("renewCount", 1))
                .andExpect(model().attribute("issueAmountYuan", "100.00"))
                .andExpect(model().attribute("renewAmountYuan", "90.00"))
                .andExpect(model().attribute("totalAmountYuan", "190.00"))
                .andExpect(content().string(containsString("记录页面会员")))
                .andExpect(content().string(containsString("优惠续费")))
                .andExpect(content().string(containsString("190.00 元")));

        mockMvc.perform(get("/records/transactions")
                        .param("keyword", "记录页面会员")
                        .param("type", "续费"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 1))
                .andExpect(content().string(containsString("90.00 元")))
                .andExpect(content().string(containsString("续费")));

        mockMvc.perform(get("/records/transactions").param("keyword", "不存在的会员"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 0))
                .andExpect(content().string(containsString("没有找到匹配的记录")));
    }

    @Test
    void recordsPageSupportsPagination() throws Exception {
        CardType cardType = cardTypeService.createCardType("分页记录卡", "次卡", "10.00", 365, 1);
        Member member = memberService.createMember("分页记录会员", "13800138031", "女", "");
        for (int i = 1; i <= 12; i++) {
            memberCardService.purchase(
                    member.getId(), cardType.getId(), null, null, "现金", "第" + i + "次", "page-token-" + i, false);
        }

        mockMvc.perform(get("/records/transactions").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 12))
                .andExpect(model().attribute("totalPages", 2))
                .andExpect(model().attribute("page", 1))
                .andExpect(content().string(containsString("第 1 / 2 页")));

        mockMvc.perform(get("/records/transactions").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("page", 2))
                .andExpect(content().string(containsString("第 2 / 2 页")));
        assertThat(memberCardService.listCardsByMember(member.getId())).hasSize(1);
    }
}