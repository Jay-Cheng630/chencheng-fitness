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
     * 办卡或续费，会员卡变动和交易记录在同一个事务里完成。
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

        if (amountCents != standardPriceCents && !confirmed) {
            throw new IllegalArgumentException("实收金额与标准价不同，请核对后勾选确认");
        }

        LocalDate today = BusinessTime.today();
        LocalDateTime now = BusinessTime.now();
        // 同一卡种再次办理才是续费；会员已有月卡后再办一张次卡属于新办卡
        String transactionType = isRenewal(memberId, cardTypeId) ? "续费" : "办卡";

        long cardId;
        if ("次卡".equals(cardType.getKind())) {
            cardId = saveOrRenewCountCard(memberId, cardType, startDate, today);
        } else {
            cardId = saveDurationCard(memberId, cardType, startDate, today);
        }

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

    /**
     * 期限卡：办理当天算第一天；未到期续费从原到期日次日开始；已过期续费从今天重新开始。
     */
    private long saveDurationCard(long memberId, CardType cardType, LocalDate requestedStartDate, LocalDate today) {
        List<MemberCard> cards = memberCardRepository.findByMemberId(memberId);
        LocalDate latestEnd = null;
        for (MemberCard card : cards) {
            if ("期限卡".equals(card.getCardKind()) && "正常".equals(card.getStatus())) {
                if (latestEnd == null || card.getEndDate().isAfter(latestEnd)) {
                    latestEnd = card.getEndDate();
                }
            }
        }

        LocalDate actualStart;
        if (latestEnd == null) {
            actualStart = requestedStartDate == null ? today : requestedStartDate;
        } else if (latestEnd.isBefore(today)) {
            actualStart = today;
        } else {
            actualStart = latestEnd.plusDays(1);
        }
        LocalDate actualEnd = actualStart.plusDays(cardType.getValidDays() - 1L);

        MemberCard card = new MemberCard();
        card.setCardNumber(CodeGenerator.next("C"));
        card.setMemberId(memberId);
        card.setCardTypeId(cardType.getId());
        card.setCardTypeName(cardType.getName());
        card.setCardKind(cardType.getKind());
        card.setPriceCents(cardType.getPriceCents());
        card.setValidDays(cardType.getValidDays());
        card.setTotalUses(null);
        card.setRemainingUses(null);
        card.setStartDate(actualStart);
        card.setEndDate(actualEnd);
        card.setStatus("正常");
        return memberCardRepository.insert(card);
    }

    /**
     * 次卡：首次办卡新增一张卡；续费在同一张卡上增加剩余次数和累计总次数。
     */
    private long saveOrRenewCountCard(long memberId, CardType cardType,
                                      LocalDate requestedStartDate, LocalDate today) {
        MemberCard existing = memberCardRepository
                .findLatestByMemberAndType(memberId, cardType.getId())
                .orElse(null);

        if (existing == null) {
            LocalDate start = requestedStartDate == null ? today : requestedStartDate;
            LocalDate end = start.plusDays(cardType.getValidDays() - 1L);

            MemberCard card = new MemberCard();
            card.setCardNumber(CodeGenerator.next("C"));
            card.setMemberId(memberId);
            card.setCardTypeId(cardType.getId());
            card.setCardTypeName(cardType.getName());
            card.setCardKind(cardType.getKind());
            card.setPriceCents(cardType.getPriceCents());
            card.setValidDays(cardType.getValidDays());
            card.setTotalUses(cardType.getTotalUses());
            card.setRemainingUses(cardType.getTotalUses());
            card.setStartDate(start);
            card.setEndDate(end);
            card.setStatus("正常");
            return memberCardRepository.insert(card);
        }

        boolean expired = today.isAfter(existing.getEndDate());
        LocalDate newStart = expired ? today : existing.getStartDate();
        LocalDate newEnd = expired
                ? today.plusDays(cardType.getValidDays() - 1L)
                : existing.getEndDate().plusDays(cardType.getValidDays());
        int newTotalUses = existing.getTotalUses() + cardType.getTotalUses();
        int newRemainingUses = existing.getRemainingUses() + cardType.getTotalUses();

        int rows = memberCardRepository.renewCountCard(
                existing.getId(), newTotalUses, newRemainingUses, newStart, newEnd, "正常");
        if (rows != 1) {
            throw new IllegalStateException("更新次卡续费失败");
        }
        return existing.getId();
    }

    public MemberCard getCard(long id) {
        return memberCardRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("会员卡不存在"));
    }

    public boolean isRenewal(long memberId, long cardTypeId) {
        return memberCardRepository.existsByMemberAndType(memberId, cardTypeId);
    }

    public List<MemberCard> listCardsByMember(long memberId) {
        return memberCardRepository.findByMemberId(memberId);
    }

    public List<MemberCard> listAllCards() {
        return memberCardRepository.findAll();
    }
}