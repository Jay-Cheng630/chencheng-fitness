package com.chencheng.fitness.service;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.repository.CheckInRepository;
import com.chencheng.fitness.repository.MemberCardRepository;
import com.chencheng.fitness.repository.MemberRepository;
import com.chencheng.fitness.support.BusinessTime;
import com.chencheng.fitness.support.CodeGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class CheckInService {

    private final MemberRepository memberRepository;
    private final MemberCardRepository memberCardRepository;
    private final CheckInRepository checkInRepository;

    public CheckInService(MemberRepository memberRepository,
                          MemberCardRepository memberCardRepository,
                          CheckInRepository checkInRepository) {
        this.memberRepository = memberRepository;
        this.memberCardRepository = memberCardRepository;
        this.checkInRepository = checkInRepository;
    }

    /**
     * 到店打卡：期限卡按天去重，次卡按次数扣减，扣次和写记录在同一个事务里完成。
     */
    @Transactional
    public CheckIn checkIn(long cardId, String requestToken) {
        String token = requestToken == null || requestToken.isBlank()
                ? CodeGenerator.requestToken()
                : requestToken.trim();
        if (token.length() > 64) {
            throw new IllegalArgumentException("请求令牌过长");
        }

        CheckIn existing = checkInRepository.findByRequestToken(token).orElse(null);
        if (existing != null) {
            return existing;
        }

        MemberCard card = memberCardRepository.findById(cardId)
                .orElseThrow(() -> new NoSuchElementException("会员卡不存在"));
        Member member = memberRepository.findById(card.getMemberId())
                .orElseThrow(() -> new NoSuchElementException("会员不存在"));

        if (!Boolean.TRUE.equals(member.getActive())) {
            throw new IllegalArgumentException("会员已停用，不能打卡");
        }
        if (!"正常".equals(card.getStatus())) {
            throw new IllegalArgumentException("会员卡状态为" + card.getStatus() + "，不能打卡");
        }

        LocalDate today = BusinessTime.today();
        LocalDateTime now = BusinessTime.now();

        if (today.isBefore(card.getStartDate())) {
            throw new IllegalArgumentException("会员卡尚未生效，开始日期为" + card.getStartDate());
        }
        if (today.isAfter(card.getEndDate())) {
            throw new IllegalArgumentException("会员卡已过期，到期日为" + card.getEndDate());
        }

        CheckIn latest = checkInRepository.findLatestByCardId(cardId).orElse(null);
        if (latest != null && Duration.between(latest.getCheckInTime(), now).getSeconds() < 60) {
            throw new IllegalArgumentException("60秒内请勿重复打卡");
        }

        String dayKey = null;
        Integer remainingUsesAfter = null;

        if ("期限卡".equals(card.getCardKind())) {
            dayKey = cardId + ":" + today;
            if (checkInRepository.findByDayKey(dayKey).isPresent()) {
                throw new IllegalArgumentException("该期限卡今天已打卡");
            }
        } else {
            if (card.getRemainingUses() == null || card.getRemainingUses() <= 0) {
                throw new IllegalArgumentException("次卡剩余次数不足，请先续费");
            }
            int rows = memberCardRepository.decrementRemainingUses(cardId);
            if (rows != 1) {
                throw new IllegalArgumentException("次卡剩余次数不足，请先续费");
            }
            MemberCard updated = memberCardRepository.findById(cardId)
                    .orElseThrow(() -> new IllegalStateException("读取扣减后的会员卡失败"));
            remainingUsesAfter = updated.getRemainingUses();
            if (remainingUsesAfter != null && remainingUsesAfter == 0) {
                memberCardRepository.updateStatus(cardId, "已用完");
            }
        }

        CheckIn checkIn = new CheckIn();
        checkIn.setCardId(cardId);
        checkIn.setMemberId(card.getMemberId());
        checkIn.setCheckInTime(now);
        checkIn.setCheckInDate(today);
        checkIn.setDayKey(dayKey);
        checkIn.setRemainingUsesAfter(remainingUsesAfter);
        checkIn.setRequestToken(token);

        long id = checkInRepository.insert(checkIn);
        return checkInRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("读取新打卡记录失败"));
    }

    public CheckIn getCheckIn(long id) {
        return checkInRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("打卡记录不存在"));
    }

    public List<CheckIn> listByMember(long memberId) {
        return checkInRepository.findByMemberId(memberId);
    }

    public List<CheckIn> listByCard(long cardId) {
        return checkInRepository.findByCardId(cardId);
    }

    public List<CheckIn> listAll() {
        return checkInRepository.findAll();
    }
}