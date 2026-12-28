package com.chencheng.fitness;

import com.chencheng.fitness.config.DemoDataInitializer;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.service.TransactionService;
import com.chencheng.fitness.support.BusinessTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fitness-demo-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@ActiveProfiles("demo")
class DemoDataInitializerTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MemberService memberService;

    @Autowired
    private MemberCardService memberCardService;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private DemoDataInitializer demoDataInitializer;

    @Test
    void initializesTwelveDemoMembersAndDoesNotInsertAgain() {
        assertThat(count("members")).isEqualTo(12);
        assertThat(count("member_cards")).isEqualTo(13);
        assertThat(count("transactions")).isEqualTo(13);
        assertThat(count("check_ins")).isEqualTo(1);

        Member zhangWei = memberByPhone("13910010001");
        List<MemberCard> zhangCards = memberCardService.listCardsByMember(zhangWei.getId());
        assertThat(zhangCards).hasSize(1);
        assertThat(zhangCards.get(0).getCardKind()).isEqualTo("期限卡");
        assertThat(zhangCards.get(0).getEndDate()).isAfter(BusinessTime.today());

        Member liNa = memberByPhone("13910010002");
        assertThat(memberCardService.listCardsByMember(liNa.getId()).get(0).getEndDate())
                .isAfter(BusinessTime.today().plusMonths(6));

        Member wangFang = memberByPhone("13910010003");
        MemberCard expiringCard = memberCardService.listCardsByMember(wangFang.getId()).get(0);
        assertThat(expiringCard.getEndDate()).isEqualTo(BusinessTime.today().plusDays(2));

        Member liuQiang = memberByPhone("13910010004");
        MemberCard expiredCard = memberCardService.listCardsByMember(liuQiang.getId()).get(0);
        assertThat(expiredCard.getEndDate()).isBefore(BusinessTime.today());
        assertThat(expiredCard.getStatus()).isEqualTo("正常");

        Member chenJing = memberByPhone("13910010005");
        MemberCard oneUseCard = memberCardService.listCardsByMember(chenJing.getId()).get(0);
        assertThat(oneUseCard.getCardKind()).isEqualTo("次卡");
        assertThat(oneUseCard.getRemainingUses()).isEqualTo(1);
        assertThat(oneUseCard.getStatus()).isEqualTo("正常");

        Member yangYang = memberByPhone("13910010006");
        MemberCard exhaustedCard = memberCardService.listCardsByMember(yangYang.getId()).get(0);
        assertThat(exhaustedCard.getCardKind()).isEqualTo("次卡");
        assertThat(exhaustedCard.getRemainingUses()).isZero();
        assertThat(exhaustedCard.getStatus()).isEqualTo("已用完");

        Member zhaoMin = memberByPhone("13910010007");
        assertThat(memberCardService.listCardsByMember(zhaoMin.getId())).isEmpty();

        Member huangLei = memberByPhone("13910010008");
        assertThat(huangLei.getActive()).isFalse();
        assertThat(memberCardService.listCardsByMember(huangLei.getId()).get(0).getEndDate())
                .isAfter(BusinessTime.today());

        Member zhouJie = memberByPhone("13910010009");
        assertThat(checkInService.hasCheckedInToday(zhouJie.getId())).isTrue();

        Member wuTing = memberByPhone("13910010010");
        List<MemberCard> wuTingCards = memberCardService.listCardsByMember(wuTing.getId());
        assertThat(wuTingCards).hasSize(2);
        assertThat(wuTingCards).extracting(MemberCard::getEndDate)
                .anyMatch(endDate -> endDate.isBefore(BusinessTime.today()))
                .anyMatch(endDate -> endDate.isAfter(BusinessTime.today()));
        List<TransactionRecord> wuTingRecords = transactionService.listByMember(wuTing.getId());
        assertThat(wuTingRecords).extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "续费");

        Member sunYue = memberByPhone("13910010011");
        List<MemberCard> sunYueCards = memberCardService.listCardsByMember(sunYue.getId());
        assertThat(sunYueCards).hasSize(2);
        assertThat(sunYueCards).filteredOn(card -> card.getCardKind().equals("次卡"))
                .singleElement()
                .extracting(MemberCard::getRemainingUses)
                .isEqualTo(3);

        Member zhengHao = memberByPhone("13910010012");
        MemberCard quarterCard = memberCardService.listCardsByMember(zhengHao.getId()).get(0);
        assertThat(quarterCard.getEndDate()).isEqualTo(BusinessTime.today().plusDays(87));

        // 再次调用初始化器也必须直接跳过：不重复插入，也不清空已有记录
        demoDataInitializer.run(new DefaultApplicationArguments(new String[0]));
        assertThat(count("members")).isEqualTo(12);
        assertThat(count("member_cards")).isEqualTo(13);
        assertThat(count("transactions")).isEqualTo(13);
        assertThat(count("check_ins")).isEqualTo(1);
    }

    private Member memberByPhone(String phone) {
        return memberService.searchMembers(phone).stream()
                .filter(member -> phone.equals(member.getPhone()))
                .findFirst()
                .orElseThrow();
    }

    private int count(String table) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return count == null ? 0 : count;
    }
}