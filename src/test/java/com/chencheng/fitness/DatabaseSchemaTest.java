package com.chencheng.fitness;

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
    }
}