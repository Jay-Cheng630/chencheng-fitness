package com.chencheng.fitness;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.service.CardTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DatabaseSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CardTypeService cardTypeService;

    @Test
    void createsAllBusinessTables() {
        List<String> tables = jdbcTemplate.queryForList(
                "SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC' ORDER BY TABLE_NAME",
                String.class);

        assertThat(tables).contains(
                "ADMINS", "MEMBERS", "CARD_TYPES", "MEMBER_CARDS", "TRANSACTIONS", "CHECK_INS");
    }

    @Test
    void seedsDefaultCardTypes() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM card_types", Integer.class);

        assertThat(count).isEqualTo(4);
        List<CardType> cardTypes = cardTypeService.listAll();
        assertThat(cardTypes).extracting(CardType::getName)
                .containsExactlyInAnyOrder("月卡", "季卡", "年卡", "次卡");
        CardType month = cardTypes.stream().filter(item -> item.getName().equals("月卡")).findFirst().orElseThrow();
        CardType season = cardTypes.stream().filter(item -> item.getName().equals("季卡")).findFirst().orElseThrow();
        CardType year = cardTypes.stream().filter(item -> item.getName().equals("年卡")).findFirst().orElseThrow();
        CardType countCard = cardTypes.stream().filter(item -> item.getName().equals("次卡")).findFirst().orElseThrow();

        assertThat(month.getKind()).isEqualTo("期限卡");
        assertThat(month.getPriceCents()).isEqualTo(19900);
        assertThat(month.getValidDays()).isEqualTo(30);
        assertThat(season.getPriceCents()).isEqualTo(49900);
        assertThat(season.getValidDays()).isEqualTo(90);
        assertThat(year.getPriceCents()).isEqualTo(159900);
        assertThat(year.getValidDays()).isEqualTo(365);
        assertThat(countCard.getKind()).isEqualTo("次卡");
        assertThat(countCard.getPriceCents()).isEqualTo(29900);
        assertThat(countCard.getTotalUses()).isEqualTo(10);
    }

    @Test
    void checkInHasUniqueMemberDateIndex() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.INDEXES "
                        + "WHERE TABLE_NAME = 'CHECK_INS' AND INDEX_NAME = 'UQ_CHECK_INS_MEMBER_DATE'",
                Integer.class);

        assertThat(count).isEqualTo(1);
    }
}