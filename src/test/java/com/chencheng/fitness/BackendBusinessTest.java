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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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
                .hasMessageContaining("手机号已登记");

        assertThatThrownBy(() -> memberService.createMember("李四", "12345", "女", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("11位手机号");
    }

    @Test
    void priceChangeDoesNotChangeHistoryAndRenewalIsSeparateCard() {
        CardType cardType = cardTypeService.createCardType("测试月卡", "期限卡", "199.00", 30, null);
        assertThat(cardType.getPriceCents()).isEqualTo(19900);

        Member member = memberService.createMember("王五", "13800138001", "男", "");
        LocalDate firstStart = LocalDate.of(2026, 12, 24);
        MemberCard firstCard = memberCardService.purchase(
                member.getId(), cardType.getId(), firstStart, null, "微信", "首次办卡", "test-token-1", false);

        assertThat(firstCard.getStartDate()).isEqualTo(firstStart);
        assertThat(firstCard.getEndDate()).isEqualTo(firstStart.plusDays(29));
        assertThat(firstCard.getCardTypeName()).isEqualTo("测试月卡");
        assertThat(firstCard.getCardKind()).isEqualTo("期限卡");
        assertThat(firstCard.getPriceCents()).isEqualTo(19900);
        assertThat(firstCard.getStatus()).isEqualTo("正常");

        List<TransactionRecord> transactions = transactionService.listByMember(member.getId());
        assertThat(transactions).hasSize(1);
        TransactionRecord firstTransaction = transactions.get(0);
        assertThat(firstTransaction.getTransactionType()).isEqualTo("办卡");
        assertThat(firstTransaction.getCardTypeName()).isEqualTo("测试月卡");
        assertThat(firstTransaction.getCardKind()).isEqualTo("期限卡");
        assertThat(firstTransaction.getValidDays()).isEqualTo(30);
        assertThat(firstTransaction.getStandardPriceCents()).isEqualTo(19900);
        assertThat(firstTransaction.getAmountCents()).isEqualTo(19900);

        cardTypeService.updateCardType(cardType.getId(), "测试月卡", "期限卡", "299.00", 30, null);

        assertThat(memberCardService.getCard(firstCard.getId()).getPriceCents()).isEqualTo(19900);
        assertThat(transactionService.getTransaction(firstTransaction.getId()).getStandardPriceCents()).isEqualTo(19900);
        assertThat(transactionService.getTransaction(firstTransaction.getId()).getCardTypeName()).isEqualTo("测试月卡");

        MemberCard secondCard = memberCardService.purchase(
                member.getId(), cardType.getId(), LocalDate.of(2027, 1, 23), null, "支付宝", "续费", "test-token-2", false);

        assertThat(secondCard.getPriceCents()).isEqualTo(29900);
        List<TransactionRecord> afterRenewal = transactionService.listByMember(member.getId());
        assertThat(afterRenewal).hasSize(2);
        TransactionRecord renewal = afterRenewal.get(0);
        assertThat(renewal.getTransactionType()).isEqualTo("续费");
        assertThat(renewal.getStandardPriceCents()).isEqualTo(29900);
        assertThat(renewal.getAmountCents()).isEqualTo(29900);
    }

    @Test
    void purchaseRequiresConfirmForPriceDiffOrOverlap() {
        CardType cardType = cardTypeService.createCardType("确认测试卡", "期限卡", "100.00", 10, null);
        Member member = memberService.createMember("赵六", "13800138002", "女", "");
        LocalDate start = LocalDate.of(2026, 12, 24);

        assertThatThrownBy(() -> memberCardService.purchase(
                member.getId(), cardType.getId(), start, "90.00", "现金", "", "confirm-token-1", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("实收金额与标准价不同");

        MemberCard discounted = memberCardService.purchase(
                member.getId(), cardType.getId(), start, "90.00", "现金", "优惠价", "confirm-token-1", true);
        TransactionRecord record = transactionService.listByMember(member.getId()).get(0);
        assertThat(record.getStandardPriceCents()).isEqualTo(10000);
        assertThat(record.getAmountCents()).isEqualTo(9000);
        assertThat(record.getTransactionType()).isEqualTo("办卡");

        assertThatThrownBy(() -> memberCardService.purchase(
                member.getId(), cardType.getId(), start, null, "现金", "", "confirm-token-2", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("有效期与已有卡重叠");

        MemberCard overlapping = memberCardService.purchase(
                member.getId(), cardType.getId(), start, null, "现金", "重叠确认", "confirm-token-2", true);
        assertThat(overlapping.getId()).isNotEqualTo(discounted.getId());
        assertThat(transactionService.listByMember(member.getId()).get(0).getTransactionType()).isEqualTo("续费");
    }

    @Test
    void countCardCheckInDecrementsAndMarksExhausted() {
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
        assertThat(checkIn.getDayKey()).isNull();
        assertThat(checkIn.getMemberId()).isEqualTo(member.getId());

        MemberCard afterCheckIn = memberCardService.getCard(card.getId());
        assertThat(afterCheckIn.getRemainingUses()).isZero();
        assertThat(afterCheckIn.getStatus()).isEqualTo("已用完");

        CheckIn repeated = checkInService.checkIn(card.getId(), "check-count-1");
        assertThat(repeated.getId()).isEqualTo(checkIn.getId());
        assertThat(checkInService.listByMember(member.getId())).hasSize(1);

        assertThatThrownBy(() -> checkInService.checkIn(card.getId(), "check-count-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("已用完");
    }

    @Test
    void durationCardCheckInSetsDayKeyAndRejectsRepeat() {
        CardType cardType = cardTypeService.createCardType("测试日卡", "期限卡", "10.00", 1, null);
        Member member = memberService.createMember("孙八", "13800138004", "女", "");
        MemberCard card = memberCardService.purchase(
                member.getId(), cardType.getId(), null, null, "银行卡", "", "duration-buy-1", false);

        CheckIn first = checkInService.checkIn(card.getId(), "day-check-1");
        String today = BusinessTime.today().toString();
        assertThat(first.getDayKey()).isEqualTo(card.getId() + ":" + today);
        assertThat(first.getRemainingUsesAfter()).isNull();

        assertThatThrownBy(() -> checkInService.checkIn(card.getId(), "day-check-2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("60秒内请勿重复打卡");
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
    }
}