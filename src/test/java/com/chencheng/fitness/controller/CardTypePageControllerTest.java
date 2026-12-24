package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.service.CardTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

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
class CardTypePageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CardTypeService cardTypeService;

    @Test
    void cardTypeListCreateEditAndValidation() throws Exception {
        mockMvc.perform(get("/card-types"))
                .andExpect(status().isOk())
                .andExpect(view().name("card-types/list"))
                .andExpect(content().string(containsString("月卡")))
                .andExpect(content().string(containsString("1599.00")))
                .andExpect(content().string(containsString("次卡")));

        MockHttpSession session = new MockHttpSession();
        MvcResult createPage = mockMvc.perform(get("/card-types/new").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("card-types/form"))
                .andReturn();
        String createToken = (String) createPage.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/card-types").session(session)
                        .param("name", "")
                        .param("kind", "期限卡")
                        .param("priceYuan", "88.00")
                        .param("validDays", "30")
                        .param("formToken", createToken))
                .andExpect(status().isOk())
                .andExpect(view().name("card-types/form"))
                .andExpect(content().string(containsString("请填写卡种名称")));

        mockMvc.perform(post("/card-types").session(session)
                        .param("name", "月卡")
                        .param("kind", "期限卡")
                        .param("priceYuan", "88.00")
                        .param("validDays", "30")
                        .param("formToken", createToken))
                .andExpect(status().isOk())
                .andExpect(view().name("card-types/form"))
                .andExpect(content().string(containsString("卡种名称已存在")));

        mockMvc.perform(post("/card-types").session(session)
                        .param("name", "测试周卡")
                        .param("kind", "期限卡")
                        .param("priceYuan", "88.00")
                        .param("validDays", "7")
                        .param("formToken", createToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/card-types"))
                .andExpect(flash().attribute("message", "卡种已保存"));
        CardType created = cardTypeService.listAll().stream()
                .filter(item -> item.getName().equals("测试周卡")).findFirst().orElseThrow();
        assertThat(created.getPriceCents()).isEqualTo(8800);
        assertThat(created.getValidDays()).isEqualTo(7);

        MvcResult editPage = mockMvc.perform(get("/card-types/" + created.getId() + "/edit").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("card-types/form"))
                .andReturn();
        String editToken = (String) editPage.getModelAndView().getModel().get("formToken");

        mockMvc.perform(post("/card-types/" + created.getId()).session(session)
                        .param("name", "测试周卡")
                        .param("kind", "期限卡")
                        .param("priceYuan", "99.00")
                        .param("validDays", "7")
                        .param("formToken", editToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/card-types"))
                .andExpect(flash().attribute("message", "卡种资料已修改"));
        assertThat(cardTypeService.getCardType(created.getId()).getPriceCents()).isEqualTo(9900);
    }

    @Test
    void cardTypeToggleRejectsDuplicateSubmit() throws Exception {
        CardType created = cardTypeService.createCardType("停用测试卡种", "期限卡", "66.00", 30, null);
        MockHttpSession session = new MockHttpSession();
        MvcResult listPage = mockMvc.perform(get("/card-types").session(session))
                .andExpect(status().isOk())
                .andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> tokens = (Map<Long, String>) listPage.getModelAndView().getModel().get("toggleTokens");
        String token = tokens.get(created.getId());

        mockMvc.perform(post("/card-types/" + created.getId() + "/toggle").session(session)
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/card-types"))
                .andExpect(flash().attribute("message", "卡种已停用"));
        assertThat(cardTypeService.getCardType(created.getId()).getActive()).isFalse();

        mockMvc.perform(post("/card-types/" + created.getId() + "/toggle").session(session)
                        .param("formToken", token))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", containsString("请勿重复提交")));
        assertThat(cardTypeService.getCardType(created.getId()).getActive()).isFalse();

        MvcResult listAfter = mockMvc.perform(get("/card-types").session(session)).andReturn();
        @SuppressWarnings("unchecked")
        Map<Long, String> newTokens = (Map<Long, String>) listAfter.getModelAndView().getModel().get("toggleTokens");
        mockMvc.perform(post("/card-types/" + created.getId() + "/toggle").session(session)
                        .param("formToken", newTokens.get(created.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("message", "卡种已恢复"));
        assertThat(cardTypeService.getCardType(created.getId()).getActive()).isTrue();
    }
}