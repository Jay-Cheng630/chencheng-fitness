package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomeControllerTest {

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
    void homePageLoads() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(content().string(containsString("陈程健身")))
                .andExpect(content().string(containsString("工作台")))
                .andExpect(content().string(not(containsString("欢迎使用"))))
                .andExpect(content().string(not(containsString("第 5 阶段"))));
    }

    @Test
    void homePageShowsRealDashboardData() throws Exception {
        CardType cardType = cardTypeService.createCardType("工作台测试月卡", "期限卡", "120.00", 3, null);
        Member member = memberService.createMember("工作台会员", "13800138040", "女", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, "120.00", "现金", "", "dashboard-token-1", false);
        checkInService.checkIn(card.getId(), "dashboard-checkin-1");

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attribute("todayVisits", 1))
                .andExpect(model().attribute("validMembers", 1))
                .andExpect(model().attribute("expiringMembers", 1))
                .andExpect(model().attribute("expiringDays", 7))
                .andExpect(model().attribute("monthIncomeYuan", "120.00"))
                .andExpect(content().string(containsString("工作台会员")))
                .andExpect(content().string(containsString("120.00")));
    }
}