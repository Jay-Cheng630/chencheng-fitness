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

        assertThat(tables).contains("ADMINS", "MEMBERS", "PLANS", "CARDS", "SALES", "VISITS");
    }

    @Test
    void seedsDefaultPlans() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM plans", Integer.class);

        assertThat(count).isEqualTo(4);
    }
}