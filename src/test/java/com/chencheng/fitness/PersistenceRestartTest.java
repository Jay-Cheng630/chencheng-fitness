package com.chencheng.fitness;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenceRestartTest {

    @TempDir
    Path tempDir;

    @Test
    void dataSurvivesContextRestartAndSchemaDoesNotClearDatabase() {
        String dbPath = tempDir.resolve("restart-test").toAbsolutePath().toString().replace('\\', '/');
        String url = "jdbc:h2:file:" + dbPath + ";DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0";

        try (ConfigurableApplicationContext first = start(url)) {
            MemberService memberService = first.getBean(MemberService.class);
            CardTypeService cardTypeService = first.getBean(CardTypeService.class);
            MemberCardService memberCardService = first.getBean(MemberCardService.class);

            Member member = memberService.createMember("重启测试", "13900139999", "男", "持久化测试");
            CardType cardType = cardTypeService.createCardType("重启测试卡", "期限卡", "88.00", 30, null);
            MemberCard card = memberCardService.purchase(
                    member.getId(), cardType.getId(), LocalDate.of(2026, 12, 24), null,
                    "现金", "重启前写入", "restart-token-1", false);

            assertThat(card.getId()).isNotNull();
            assertThat(cardTypeService.listAll()).hasSize(5);
        }

        try (ConfigurableApplicationContext second = start(url)) {
            MemberService memberService = second.getBean(MemberService.class);
            CardTypeService cardTypeService = second.getBean(CardTypeService.class);
            MemberCardService memberCardService = second.getBean(MemberCardService.class);
            TransactionService transactionService = second.getBean(TransactionService.class);

            List<Member> members = memberService.searchMembers("重启测试");
            assertThat(members).hasSize(1);
            assertThat(members.get(0).getPhone()).isEqualTo("13900139999");

            List<CardType> cardTypes = cardTypeService.listAll();
            assertThat(cardTypes).extracting(CardType::getName)
                    .contains("月卡", "季卡", "年卡", "次卡", "重启测试卡");
            assertThat(cardTypes).hasSize(5);

            Long memberId = members.get(0).getId();
            assertThat(memberCardService.listCardsByMember(memberId)).hasSize(1);
            assertThat(transactionService.listByMember(memberId)).hasSize(1);
        }
    }

    @Test
    void renamedDefaultCardTypeIsNotReinsertedOnRestart() {
        String dbPath = tempDir.resolve("renamed-card-type-test").toAbsolutePath().toString().replace('\\', '/');
        String url = "jdbc:h2:file:" + dbPath + ";DB_CLOSE_ON_EXIT=FALSE;WRITE_DELAY=0";

        try (ConfigurableApplicationContext first = start(url)) {
            CardTypeService cardTypeService = first.getBean(CardTypeService.class);
            CardType monthCard = cardTypeService.listAll().stream()
                    .filter(item -> item.getName().equals("月卡"))
                    .findFirst().orElseThrow();
            cardTypeService.updateCardType(monthCard.getId(), "标准月卡", "期限卡", "199.00", 30, null);
            assertThat(cardTypeService.listAll()).extracting(CardType::getName)
                    .containsExactlyInAnyOrder("标准月卡", "季卡", "年卡", "次卡");
        }

        try (ConfigurableApplicationContext second = start(url)) {
            CardTypeService cardTypeService = second.getBean(CardTypeService.class);
            assertThat(cardTypeService.listAll()).hasSize(4);
            assertThat(cardTypeService.listAll()).extracting(CardType::getName)
                    .contains("标准月卡")
                    .doesNotContain("月卡");
        }
    }

    private ConfigurableApplicationContext start(String url) {
        return new SpringApplicationBuilder(ChenchengFitnessApplication.class)
                .web(WebApplicationType.NONE)
                .run("--server.port=0",
                        "--spring.datasource.url=" + url,
                        "--spring.h2.console.enabled=false");
    }
}