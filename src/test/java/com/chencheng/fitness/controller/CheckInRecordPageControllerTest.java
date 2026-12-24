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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CheckInRecordPageControllerTest {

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
    void recordsPageShowsCheckInsAndFilters() throws Exception {
        CardType cardType = cardTypeService.createCardType("打卡记录次卡", "次卡", "99.00", 365, 10);
        Member member = memberService.createMember("打卡记录会员", "13800138041", "男", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", "record-checkin-buy-1", false);
        checkInService.checkIn(card.getId(), "record-checkin-1");

        mockMvc.perform(get("/records/check-ins"))
                .andExpect(status().isOk())
                .andExpect(view().name("check-ins/list"))
                .andExpect(model().attribute("totalItems", 1))
                .andExpect(model().attribute("totalPages", 1))
                .andExpect(model().attribute("page", 1))
                .andExpect(content().string(containsString("到店打卡记录")))
                .andExpect(content().string(containsString("打卡记录会员")))
                .andExpect(content().string(containsString("13800138041")))
                .andExpect(content().string(containsString(card.getCardNumber())))
                .andExpect(content().string(containsString("打卡记录次卡")))
                .andExpect(content().string(containsString("9 次")));

        mockMvc.perform(get("/records/check-ins").param("keyword", "打卡记录会员"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 1));

        mockMvc.perform(get("/records/check-ins").param("keyword", "不存在的会员"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 0))
                .andExpect(content().string(containsString("没有找到匹配的打卡记录")));

        mockMvc.perform(get("/records/check-ins").param("date", BusinessTime.today().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 1));

        mockMvc.perform(get("/records/check-ins").param("date", "2020-01-01"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 0));
    }

    @Test
    void recordsPageSupportsPagination() throws Exception {
        CardType cardType = cardTypeService.createCardType("打卡记录分页卡", "次卡", "10.00", 365, 30);
        for (int i = 1; i <= 12; i++) {
            String phone = String.format("13800138%03d", 100 + i);
            Member member = memberService.createMember("分页打卡会员" + i, phone, "女", "");
            MemberCard card = memberCardService.purchase(
                    member.getId(), cardType.getId(), null, null, "现金", "", "page-check-buy-" + i, false);
            checkInService.checkIn(card.getId(), "page-check-record-" + i);
        }

        mockMvc.perform(get("/records/check-ins").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("totalItems", 12))
                .andExpect(model().attribute("totalPages", 2))
                .andExpect(model().attribute("page", 1))
                .andExpect(content().string(containsString("第 1 / 2 页")));

        mockMvc.perform(get("/records/check-ins").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("page", 2))
                .andExpect(content().string(containsString("第 2 / 2 页")));
    }
}