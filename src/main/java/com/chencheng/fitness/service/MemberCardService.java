package com.chencheng.fitness.service;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.repository.CardTypeRepository;
import com.chencheng.fitness.repository.MemberCardRepository;
import com.chencheng.fitness.repository.MemberRepository;
import com.chencheng.fitness.repository.TransactionRepository;
import com.chencheng.fitness.support.BusinessTime;
import com.chencheng.fitness.support.CodeGenerator;
import com.chencheng.fitness.support.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class MemberCardService {

    private static final List<String> PAYMENT_METHODS = List.of("现金", "微信", "支付宝", "银行卡");

    private final MemberRepository memberRepository;
    private final CardTypeRepository cardTypeRepository;
    private final MemberCardRepository memberCardRepository;
    private final TransactionRepository transactionRepository;

    public MemberCardService(MemberRepository memberRepository,
                             CardTypeRepository cardTypeRepository,
                             MemberCardRepository memberCardRepository,
                             TransactionRepository transactionRepository) {
        this.memberRepository = memberRepository;
        this.cardTypeRepository = cardTypeRepository;
        this.memberCardRepository = memberCardRepository;
        this.transactionRepository = transactionRepository;
    }

    /**
     * 办卡或续费：一张新卡对应一条交易，卡和交易在同一个事务里写入。
     */
    @Transactional
    public MemberCard purchase(long memberId,
                               long cardTypeId,
                               LocalDate startDate,
                               String amountYuan,
                               String paymentMethod,
                               String note,
                               String requestToken,
                               boolean confirmed) {
        String token = requestToken == null || requestToken.isBlank()
                ? CodeGenerator.requestToken()
                : requestToken.trim();
        if (token.length() > 64) {
            throw new IllegalArgumentException("请求令牌过长");
        }

        TransactionRecord existing = transactionRepository.findByRequestToken(token).orElse(null);
        if (existing != null) {
            return getCard(existing.getCardId());
        }

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NoSuchElementException("会员不存在"));
        if (!Boolean.TRUE.equals(member.getActive())) {
            throw new IllegalArgumentException("会员已停用，不能办卡或续费");
        }

        CardType cardType = cardTypeRepository.findById(cardTypeId)
                .orElseThrow(() -> new NoSuchElementException("卡种不存在"));
        if (!Boolean.TRUE.equals(cardType.getActive())) {
            throw new IllegalArgumentException("卡种已停用，不能办理");
        }

        LocalDate actualStart = startDate == null ? BusinessTime.today() : startDate;
        LocalDate actualEnd = actualStart.plusDays(cardType.getValidDays() - 1L);

        int standardPriceCents = cardType.getPriceCents();
        int amountCents = amountYuan == null || amountYuan.isBlank()
                ? standardPriceCents
                : Money.parseYuanToCents(amountYuan);

        String normalizedPaymentMethod = paymentMethod == null ? "" : paymentMethod.trim();
        if (!PAYMENT_METHODS.contains(normalizedPaymentMethod)) {
            throw new IllegalArgumentException("支付方式只能是现金、微信、支付宝或银行卡");
        }

        String normalizedNote = note == null ? "" : note.trim();
        if (normalizedNote.length() > 500) {
            throw new IllegalArgumentException("备注不能超过500个字");
        }

        boolean priceDiff = amountCents != standardPriceCents;
        boolean overlap = memberCardRepository.countOverlapping(memberId, actualStart, actualEnd) > 0;
        if ((priceDiff || overlap) && !confirmed) {
            List<String> reasons = new ArrayList<>();
            if (priceDiff) {
                reasons.add("实收金额与标准价不同");
            }
            if (overlap) {
                reasons.add("新卡有效期与已有卡重叠");
            }
            throw new IllegalArgumentException(String.join("，", reasons) + "，请核对后勾选确认");
        }

        String transactionType = memberCardRepository.countByMemberId(memberId) > 0 ? "续费" : "办卡";
        LocalDateTime now = BusinessTime.now();

        MemberCard card = new MemberCard();
        card.setCardNumber(CodeGenerator.next("C"));
        card.setMemberId(memberId);
        card.setCardTypeId(cardTypeId);
        card.setCardTypeName(cardType.getName());
        card.setCardKind(cardType.getKind());
        card.setPriceCents(standardPriceCents);
        card.setValidDays(cardType.getValidDays());
        card.setTotalUses(cardType.getTotalUses());
        card.setRemainingUses("次卡".equals(cardType.getKind()) ? cardType.getTotalUses() : null);
        card.setStartDate(actualStart);
        card.setEndDate(actualEnd);
        card.setStatus("正常");
        long cardId = memberCardRepository.insert(card);

        TransactionRecord record = new TransactionRecord();
        record.setTransactionNumber(CodeGenerator.next("T"));
        record.setCardId(cardId);
        record.setCardTypeId(cardTypeId);
        record.setCardTypeName(cardType.getName());
        record.setCardKind(cardType.getKind());
        record.setValidDays(cardType.getValidDays());
        record.setTotalUses(cardType.getTotalUses());
        record.setStandardPriceCents(standardPriceCents);
        record.setAmountCents(amountCents);
        record.setPaymentMethod(normalizedPaymentMethod);
        record.setTransactionType(transactionType);
        record.setNote(normalizedNote);
        record.setTransactionTime(now);
        record.setRequestToken(token);
        transactionRepository.insert(record);

        return getCard(cardId);
    }

    public MemberCard getCard(long id) {
        return memberCardRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("会员卡不存在"));
    }

    public List<MemberCard> listCardsByMember(long memberId) {
        return memberCardRepository.findByMemberId(memberId);
    }

    public List<MemberCard> listAllCards() {
        return memberCardRepository.findAll();
    }
}