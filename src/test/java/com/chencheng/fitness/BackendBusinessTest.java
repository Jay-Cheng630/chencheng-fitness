package com.chencheng.fitness;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.service.TransactionService;
import com.chencheng.fitness.support.BusinessTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BackendBusinessTest {

    @Autowired
    private MemberService memberService;

    @Autowired
    private CardTypeService cardTypeService;

    @Autowired
    private MemberCardService memberCardService;

    @Autowired
    private CheckInService checkInService;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void memberCreateSearchAndDuplicatePhoneCheck() {
        Member member = memberService.createMember("张三", "13800138000", "男", "老会员介绍");

        assertThat(member.getId()).isNotNull();
        assertThat(member.getMemberNumber()).startsWith("M");
        assertThat(member.getActive()).isTrue();
        assertThat(member.getRegisteredAt()).isNotNull();
        assertThat(memberService.searchMembers("13800138000")).hasSize(1);
        assertThat(memberService.searchMembers("张三")).hasSize(1);

        assertThatThrownBy(() -> memberService.createMember("李四", "13800138000", "女", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("已经登记");

        assertThatThrownBy(() -> memberService.createMember("李四", "12345", "女", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("11位手机号");
    }

    @Test
    void durationCardDateRulesForFirstDayAndRenewal() {
        CardType monthCard = cardTypeService.createCardType("规则测试月卡", "期限卡", "199.00", 30, null);

        Member januaryMember = memberService.createMember("一月测试", "13800138010", "男", "");
        MemberCard januaryCard = memberCardService.purchase(
                januaryMember.getId(), monthCard.getId(), LocalDate.of(2027, 1, 1),
                null, "微信", "", "date-token-1", false);
        assertThat(januaryCard.getStartDate()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(januaryCard.getEndDate()).isEqualTo(LocalDate.of(2027, 1, 30));
        // 1月30日仍在有效期内，1月31日才过期
        assertThat(januaryCard.getEndDate().isBefore(LocalDate.of(2027, 1, 31))).isTrue();

        LocalDate today = BusinessTime.today();
        Member renewMember = memberService.createMember("续费测试", "13800138011", "男", "");
        MemberCard firstCard = memberCardService.purchase(
                renewMember.getId(), monthCard.getId(), today, null, "现金", "", "date-token-2", false);
        assertThat(firstCard.getStartDate()).isEqualTo(today);
        assertThat(firstCard.getEndDate()).isEqualTo(today.plusDays(29));

        // 未到期续费：从原到期日的下一天接着算
        MemberCard renewedCard = memberCardService.purchase(
                renewMember.getId(), monthCard.getId(), null, null, "现金", "", "date-token-3", false);
        assertThat(renewedCard.getId()).isNotEqualTo(firstCard.getId());
        assertThat(renewedCard.getStartDate()).isEqualTo(firstCard.getEndDate().plusDays(1));
        assertThat(renewedCard.getEndDate()).isEqualTo(firstCard.getEndDate().plusDays(30));
        List<TransactionRecord> renewRecords = transactionService.listByMember(renewMember.getId());
        assertThat(renewRecords).hasSize(2);
        assertThat(renewRecords).extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "续费");

        // 已过期续费：从续费当天重新计算
        Member expiredMember = memberService.createMember("过期测试", "13800138012", "女", "");
        MemberCard expiredCard = memberCardService.purchase(
                expiredMember.getId(), monthCard.getId(), today.minusDays(40),
                null, "银行卡", "", "date-token-4", false);
        assertThat(expiredCard.getEndDate()).isEqualTo(today.minusDays(11));
        MemberCard restartedCard = memberCardService.purchase(
                expiredMember.getId(), monthCard.getId(), null, null, "现金", "", "date-token-5", false);
        assertThat(restartedCard.getStartDate()).isEqualTo(today);
        assertThat(restartedCard.getEndDate()).isEqualTo(today.plusDays(29));
        assertThat(memberCardService.getCard(expiredCard.getId()).getEndDate()).isEqualTo(today.minusDays(11));
    }

    @Test
    void priceChangeDoesNotChangeHistoryAndRenewalUsesNewPrice() {
        CardType cardType = cardTypeService.createCardType("调价测试月卡", "期限卡", "199.00", 30, null);
        Member member = memberService.createMember("王五", "13800138001", "男", "");
        LocalDate today = BusinessTime.today();

        MemberCard firstCard = memberCardService.purchase(
                member.getId(), cardType.getId(), today, null, "微信", "首次办卡", "price-token-1", false);
        List<TransactionRecord> before = transactionService.listByMember(member.getId());
        assertThat(before).hasSize(1);
        TransactionRecord firstTransaction = before.get(0);
        assertThat(firstTransaction.getTransactionType()).isEqualTo("办卡");
        assertThat(firstTransaction.getStandardPriceCents()).isEqualTo(19900);
        assertThat(firstTransaction.getAmountCents()).isEqualTo(19900);

        cardTypeService.updateCardType(cardType.getId(), "调价测试月卡", "期限卡", "299.00", 30, null);

        assertThat(memberCardService.getCard(firstCard.getId()).getPriceCents()).isEqualTo(19900);
        assertThat(transactionService.getTransaction(firstTransaction.getId()).getStandardPriceCents()).isEqualTo(19900);
        assertThat(transactionService.getTransaction(firstTransaction.getId()).getAmountCents()).isEqualTo(19900);

        MemberCard renewalCard = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "支付宝", "续费", "price-token-2", false);
        assertThat(renewalCard.getPriceCents()).isEqualTo(29900);
        assertThat(renewalCard.getStartDate()).isEqualTo(firstCard.getEndDate().plusDays(1));
        List<TransactionRecord> after = transactionService.listByMember(member.getId());
        assertThat(after).hasSize(2);
        TransactionRecord renewal = after.stream()
                .filter(item -> item.getTransactionType().equals("续费"))
                .findFirst().orElseThrow();
        assertThat(renewal.getCardId()).isEqualTo(renewalCard.getId());
        assertThat(renewal.getStandardPriceCents()).isEqualTo(29900);
        assertThat(renewal.getAmountCents()).isEqualTo(29900);
    }

    @Test
    void priceDifferenceRequiresConfirmAndRenewalDoesNotRequireOverlapConfirm() {
        CardType cardType = cardTypeService.createCardType("确认测试卡", "期限卡", "100.00", 10, null);
        Member member = memberService.createMember("赵六", "13800138002", "女", "");

        assertThatThrownBy(() -> memberCardService.purchase(
                member.getId(), cardType.getId(), null, "90.00", "现金", "", "confirm-token-1", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("实收金额与标准价不同");

        MemberCard discounted = memberCardService.purchase(
                member.getId(), cardType.getId(), null, "90.00", "现金", "优惠价", "confirm-token-1", true);
        TransactionRecord record = transactionService.listByMember(member.getId()).get(0);
        assertThat(record.getStandardPriceCents()).isEqualTo(10000);
        assertThat(record.getAmountCents()).isEqualTo(9000);
        assertThat(record.getTransactionType()).isEqualTo("办卡");

        assertThatThrownBy(() -> memberCardService.purchase(
                member.getId(), cardType.getId(), null, "80.00", "现金", "", "confirm-token-2", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("实收金额与标准价不同");

        MemberCard renewal = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", "confirm-token-2", true);
        assertThat(renewal.getId()).isNotEqualTo(discounted.getId());
        assertThat(renewal.getStartDate()).isEqualTo(discounted.getEndDate().plusDays(1));
        assertThat(transactionService.listByMember(member.getId()).get(0).getTransactionType()).isEqualTo("续费");
    }

    @Test
    void countCardRenewalAddsUsesOnSameCardAndDuplicateTokenIsBlocked() {
        CardType countType = cardTypeService.createCardType("测试次卡", "次卡", "299.00", 365, 10);
        Member member = memberService.createMember("次卡会员", "13800138013", "男", "");
        LocalDate today = BusinessTime.today();

        MemberCard firstCard = memberCardService.purchase(
                member.getId(), countType.getId(), today, null, "微信", "", "count-token-1", false);
        assertThat(firstCard.getCardKind()).isEqualTo("次卡");
        assertThat(firstCard.getTotalUses()).isEqualTo(10);
        assertThat(firstCard.getRemainingUses()).isEqualTo(10);
        assertThat(firstCard.getEndDate()).isEqualTo(today.plusDays(364));

        MemberCard renewed = memberCardService.purchase(
                member.getId(), countType.getId(), null, null, "现金", "续费加次数", "count-token-2", false);
        assertThat(renewed.getId()).isEqualTo(firstCard.getId());
        assertThat(renewed.getTotalUses()).isEqualTo(20);
        assertThat(renewed.getRemainingUses()).isEqualTo(20);
        assertThat(renewed.getStartDate()).isEqualTo(today);
        assertThat(renewed.getEndDate()).isEqualTo(firstCard.getEndDate().plusDays(365));

        List<TransactionRecord> transactions = transactionService.listByMember(member.getId());
        assertThat(transactions).hasSize(2);
        assertThat(transactions).extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "续费");
        assertThat(transactions).allMatch(item -> item.getCardId().equals(firstCard.getId()));

        MemberCard duplicate = memberCardService.purchase(
                member.getId(), countType.getId(), null, null, "现金", "重复提交", "count-token-2", false);
        assertThat(duplicate.getId()).isEqualTo(firstCard.getId());
        assertThat(duplicate.getRemainingUses()).isEqualTo(20);
        assertThat(transactionService.listByMember(member.getId())).hasSize(2);
    }

    @Test
    void expiredCountCardRenewalRestartsValidityAndAddsUses() {
        CardType shortCount = cardTypeService.createCardType("短期测试次卡", "次卡", "99.00", 30, 5);
        Member member = memberService.createMember("过期次卡会员", "13800138014", "女", "");
        LocalDate today = BusinessTime.today();

        MemberCard expired = memberCardService.purchase(
                member.getId(), shortCount.getId(), today.minusDays(40), null, "现金", "", "expired-count-1", false);
        assertThat(expired.getEndDate()).isEqualTo(today.minusDays(11));
        assertThat(expired.getRemainingUses()).isEqualTo(5);

        MemberCard renewed = memberCardService.purchase(
                member.getId(), shortCount.getId(), null, null, "现金", "过期续费", "expired-count-2", false);
        assertThat(renewed.getId()).isEqualTo(expired.getId());
        assertThat(renewed.getRemainingUses()).isEqualTo(10);
        assertThat(renewed.getTotalUses()).isEqualTo(10);
        assertThat(renewed.getStartDate()).isEqualTo(today);
        assertThat(renewed.getEndDate()).isEqualTo(today.plusDays(29));
        assertThat(renewed.getStatus()).isEqualTo("正常");
    }

    @Test
    void countCardCheckInDecrementsAndMarksExhaustedThenRenewalRestores() {
        CardType cardType = cardTypeService.createCardType("测试体验次卡", "次卡", "9.90", 30, 1);
        assertThat(cardType.getPriceCents()).isEqualTo(990);

        Member member = memberService.createMember("钱七", "13800138003", "男", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", "count-buy-1", false);
        assertThat(card.getTotalUses()).isEqualTo(1);
        assertThat(card.getRemainingUses()).isEqualTo(1);
        assertThat(card.getCardKind()).isEqualTo("次卡");

        CheckIn checkIn = checkInService.checkIn(card.getId(), "check-count-1");
        assertThat(checkIn.getRemainingUsesAfter()).isZero();
        assertThat(checkIn.getDayKey()).isEqualTo(member.getId() + ":" + BusinessTime.today());
        assertThat(checkIn.getMemberId()).isEqualTo(member.getId());

        MemberCard afterCheckIn = memberCardService.getCard(card.getId());
        assertThat(afterCheckIn.getRemainingUses()).isZero();
        assertThat(afterCheckIn.getStatus()).isEqualTo("已用完");

        CheckIn repeated = checkInService.checkIn(card.getId(), "check-count-1");
        assertThat(repeated.getId()).isEqualTo(checkIn.getId());
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);

        // 同一天换一个请求令牌再打卡：不扣次、不新增记录
        assertThatThrownBy(() -> checkInService.checkIn(card.getId(), "check-count-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("剩余次数为 0");
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);
        assertThat(memberCardService.getCard(card.getId()).getRemainingUses()).isZero();

        MemberCard renewed = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "用完后续费", "count-renew-1", false);
        assertThat(renewed.getId()).isEqualTo(card.getId());
        assertThat(renewed.getTotalUses()).isEqualTo(2);
        assertThat(renewed.getRemainingUses()).isEqualTo(1);
        assertThat(renewed.getStatus()).isEqualTo("正常");
        assertThat(memberCardService.getCard(card.getId()).getRemainingUses()).isEqualTo(1);
    }

    @Test
    void multipleCardsCheckInUsesOnlyTheSelectedCard() {
        CardType timeType = cardTypeService.createCardType("多卡月卡", "期限卡", "199.00", 30, null);
        CardType countType = cardTypeService.createCardType("多卡次卡", "次卡", "299.00", 365, 10);
        Member member = memberService.createMember("多卡会员", "13800138015", "男", "");
        LocalDate today = BusinessTime.today();

        MemberCard timeCard = memberCardService.purchase(
                member.getId(), timeType.getId(), today, null, "现金", "", "multi-buy-1", false);
        MemberCard countCard = memberCardService.purchase(
                member.getId(), countType.getId(), today, null, "现金", "", "multi-buy-2", false);
        assertThat(countCard.getId()).isNotEqualTo(timeCard.getId());

        CheckIn countCheck = checkInService.checkIn(countCard.getId(), "multi-check-1");
        assertThat(countCheck.getCardId()).isEqualTo(countCard.getId());
        assertThat(countCheck.getRemainingUsesAfter()).isEqualTo(9);
        assertThat(memberCardService.getCard(countCard.getId()).getRemainingUses()).isEqualTo(9);
        assertThat(memberCardService.getCard(timeCard.getId()).getStatus()).isEqualTo("正常");

        // 演示规则：每位会员每天最多成功打卡一次，换另一张卡同一天也不能再打
        assertThatThrownBy(() -> checkInService.checkIn(timeCard.getId(), "multi-check-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("今天已经打过卡");
        assertThat(memberCardService.getCard(countCard.getId()).getRemainingUses()).isEqualTo(9);
        assertThat(memberCardService.getCard(timeCard.getId()).getStatus()).isEqualTo("正常");
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);
        assertThat(checkInService.listByCard(timeCard.getId())).isEmpty();
        assertThat(countCheck.getDayKey()).isEqualTo(member.getId() + ":" + BusinessTime.today());
    }

    @Test
    void durationCardCheckInSetsDayKeyAndRejectsRepeat() {
        CardType cardType = cardTypeService.createCardType("测试日卡", "期限卡", "10.00", 1, null);
        Member member = memberService.createMember("孙八", "13800138004", "女", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "银行卡", "", "duration-buy-1", false);

        CheckIn first = checkInService.checkIn(card.getId(), "day-check-1");
        String today = BusinessTime.today().toString();
        assertThat(first.getDayKey()).isEqualTo(member.getId() + ":" + today);
        assertThat(first.getRemainingUsesAfter()).isNull();

        assertThatThrownBy(() -> checkInService.checkIn(card.getId(), "day-check-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("今天已经打过卡");
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);
    }

    @Test
    void checkInRejectsNoCardExpiredZeroCountAndOtherMembersCard() {
        // 没有办理会员卡
        Member noCardMember = memberService.createMember("无卡会员", "13800138017", "男", "");
        assertThatThrownBy(() -> checkInService.checkInForMember(noCardMember.getId(), null, "noc-token-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("还没有办理会员卡");

        // 会员卡已过期：不写打卡记录，卡片状态和剩余次数不变
        CardType monthCard = cardTypeService.createCardType("过期打卡测试月卡", "期限卡", "199.00", 30, null);
        Member expiredMember = memberService.createMember("打卡过期会员", "13800138018", "女", "");
        MemberCard expiredCard = memberCardService.purchase(
                expiredMember.getId(), monthCard.getId(), BusinessTime.today().minusDays(40),
                null, "现金", "", "expired-card-token", false);
        assertThatThrownBy(() -> checkInService.checkIn(expiredCard.getId(), "expired-check-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("已过期");
        assertThat(checkInService.listByMember(expiredMember.getId())).isEmpty();
        assertThat(memberCardService.getCard(expiredCard.getId()).getStatus()).isEqualTo("正常");

        // 次卡剩余次数为 0：直接拦截，不扣次、不写打卡记录
        CardType countType = cardTypeService.createCardType("零次测试次卡", "次卡", "99.00", 30, 2);
        Member zeroMember = memberService.createMember("零次打卡会员", "13800138019", "男", "");
        MemberCard zeroCard = memberCardService.purchase(
                zeroMember.getId(), countType.getId(), null, null, "现金", "", "zero-count-buy", false);
        jdbcTemplate.update("UPDATE member_cards SET remaining_uses = 0 WHERE id = ?", zeroCard.getId());
        assertThatThrownBy(() -> checkInService.checkIn(zeroCard.getId(), "zero-check-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("剩余次数为 0");
        assertThat(checkInService.listByMember(zeroMember.getId())).isEmpty();
        assertThat(memberCardService.getCard(zeroCard.getId()).getRemainingUses()).isZero();

        // 页面打卡必须使用该会员自己的卡
        Member otherMember = memberService.createMember("另一张卡会员", "13800138023", "女", "");
        memberCardService.purchase(
                otherMember.getId(), countType.getId(), null, null, "现金", "", "other-member-buy", false);
        assertThatThrownBy(() -> checkInService.checkInForMember(
                otherMember.getId(), expiredCard.getId(), "other-member-token"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("不属于该会员");
    }

    @Test
    void transactionSearchFilterAndAmountSummaryUseActualAmounts() {
        CardType cardType = cardTypeService.createCardType("统计测试卡", "期限卡", "100.00", 30, null);
        Member member = memberService.createMember("统计会员", "13800138016", "男", "");

        memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "首次", "summary-token-1", false);
        memberCardService.purchase(
                member.getId(), cardType.getId(), null, "90.00", "微信", "优惠续费", "summary-token-2", true);

        assertThat(transactionService.count("统计会员", "")).isEqualTo(2);
        assertThat(transactionService.count("13800138016", "")).isEqualTo(2);
        assertThat(transactionService.count("", "办卡")).isGreaterThanOrEqualTo(1);
        assertThat(transactionService.search("统计会员", "续费", 1, 10)).hasSize(1);
        assertThat(transactionService.sumAmountCents("办卡")).isGreaterThanOrEqualTo(10000L);
        assertThat(transactionService.sumAmountCents("续费")).isGreaterThanOrEqualTo(9000L);
        assertThat(transactionService.sumAmountCents(""))
                .isEqualTo(transactionService.sumAmountCents("办卡") + transactionService.sumAmountCents("续费"));
    }

    @Test
    void expiryDayIsAllowedButNextDayIsRejected() {
        CardType monthCard = cardTypeService.createCardType("到期边界月卡", "期限卡", "199.00", 30, null);
        LocalDate today = BusinessTime.today();

        Member lastValidDayMember = memberService.createMember("到期日当天会员", "13800138022", "男", "");
        MemberCard lastValidDayCard = memberCardService.purchase(lastValidDayMember.getId(), monthCard.getId(),
                today.minusDays(29), null, "现金", "", "expiry-token-1", false);
        assertThat(lastValidDayCard.getEndDate()).isEqualTo(today);
        assertThat(checkInService.checkIn(lastValidDayCard.getId(), "expiry-checkin-1")).isNotNull();

        Member expiredMember = memberService.createMember("过期一天会员", "13800138023", "男", "");
        MemberCard expiredCard = memberCardService.purchase(expiredMember.getId(), monthCard.getId(),
                today.minusDays(30), null, "现金", "", "expiry-token-2", false);
        assertThat(expiredCard.getEndDate()).isEqualTo(today.minusDays(1));
        assertThatThrownBy(() -> checkInService.checkIn(expiredCard.getId(), "expiry-checkin-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("会员卡已过期");
    }

    @Test
    void currentMonthIncomeUsesHalfOpenMonthBoundary() {
        CardType monthCard = cardTypeService.createCardType("月收入边界月卡", "期限卡", "100.00", 30, null);
        LocalDate today = BusinessTime.today();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime nextMonthStart = monthStart.plusMonths(1);

        purchaseAt("月收入上月会员", "13800138030", "income-token-1", monthCard, monthStart.minusNanos(1_000_000));
        purchaseAt("月收入月初会员", "13800138031", "income-token-2", monthCard, monthStart);
        purchaseAt("月收入月末会员", "13800138032", "income-token-3", monthCard, nextMonthStart.minusNanos(1_000_000));
        purchaseAt("月收入下月会员", "13800138033", "income-token-4", monthCard, nextMonthStart);

        assertThat(transactionService.sumCurrentMonthIncomeCents()).isEqualTo(20000);
    }

    private void purchaseAt(String name, String phone, String token,
                            CardType cardType, LocalDateTime transactionTime) {
        Member member = memberService.createMember(name, phone, "男", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", token, false);
        jdbcTemplate.update("UPDATE transactions SET transaction_time = ? WHERE card_id = ?", transactionTime, card.getId());
    }

    @Test
    void differentCardTypeIsNewPurchaseWhileSameTypeIsRenewal() {
        CardType monthCard = cardTypeService.createCardType("分类测试月卡", "期限卡", "199.00", 30, null);
        CardType countCard = cardTypeService.createCardType("分类测试次卡", "次卡", "299.00", 365, 10);
        Member member = memberService.createMember("分类测试会员", "13800138024", "男", "");

        MemberCard monthCardRecord = memberCardService.purchase(
                member.getId(), monthCard.getId(), null, null, "现金", "", "type-token-1", false);
        MemberCard countCardRecord = memberCardService.purchase(
                member.getId(), countCard.getId(), null, null, "现金", "", "type-token-2", false);
        MemberCard renewedCountCard = memberCardService.purchase(
                member.getId(), countCard.getId(), null, null, "现金", "", "type-token-3", false);

        // 办另一种卡是新办卡，不是在原月卡上续费；同一种次卡再次办理才是续费
        assertThat(monthCardRecord.getId()).isNotEqualTo(countCardRecord.getId());
        assertThat(renewedCountCard.getId()).isEqualTo(countCardRecord.getId());
        List<TransactionRecord> records = transactionService.listByMember(member.getId());
        assertThat(records).hasSize(3);
        assertThat(records).extracting(TransactionRecord::getTransactionType)
                .containsExactlyInAnyOrder("办卡", "办卡", "续费");
    }

    @Test
    void inactiveMemberCannotPurchaseOrCheckIn() {
        CardType cardType = cardTypeService.createCardType("停用测试卡", "期限卡", "50.00", 30, null);
        Member member = memberService.createMember("周九", "13800138005", "男", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", "inactive-buy-1", false);

        Member disabled = memberService.toggleActive(member.getId());
        assertThat(disabled.getActive()).isFalse();

        assertThatThrownBy(() -> memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "现金", "", "inactive-buy-2", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("会员已停用");

        assertThatThrownBy(() -> checkInService.checkIn(card.getId(), "inactive-check-1"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("会员已停用");
        assertThatThrownBy(() -> checkInService.checkInForMember(member.getId(), card.getId(), "inactive-check-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("会员已停用");
        assertThat(checkInService.listByMember(member.getId())).isEmpty();
    }
}