package com.chencheng.fitness.service;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.repository.CheckInRepository;
import com.chencheng.fitness.repository.MemberCardRepository;
import com.chencheng.fitness.repository.MemberRepository;
import com.chencheng.fitness.support.BusinessTime;
import com.chencheng.fitness.support.CodeGenerator;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
     * 接口打卡：按传入的 cardId 明确使用哪张卡。
     */
    @Transactional
    public CheckIn checkIn(long cardId, String requestToken) {
        String token = normalizeToken(requestToken);
        CheckIn existing = checkInRepository.findByRequestToken(token).orElse(null);
        if (existing != null) {
            return existing;
        }

        MemberCard card = memberCardRepository.findById(cardId)
                .orElseThrow(() -> new NoSuchElementException("会员卡不存在"));
        Member member = memberRepository.findById(card.getMemberId())
                .orElseThrow(() -> new NoSuchElementException("会员不存在"));
        return performCheckIn(member, card, token);
    }

    /**
     * 页面打卡：先按会员校验是否办过卡，再明确使用选中的那张卡。
     */
    @Transactional
    public CheckIn checkInForMember(long memberId, Long cardId, String requestToken) {
        String token = normalizeToken(requestToken);
        CheckIn existing = checkInRepository.findByRequestToken(token).orElse(null);
        if (existing != null) {
            return existing;
        }

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NoSuchElementException("会员不存在"));
        if (!Boolean.TRUE.equals(member.getActive())) {
            throw new IllegalArgumentException("会员已停用，不能打卡");
        }

        List<MemberCard> cards = memberCardRepository.findByMemberId(memberId);
        if (cards.isEmpty()) {
            throw new IllegalArgumentException("该会员还没有办理会员卡");
        }
        if (cardId == null) {
            throw new IllegalArgumentException("请选择本次打卡使用的会员卡");
        }
        MemberCard card = memberCardRepository.findById(cardId)
                .orElseThrow(() -> new IllegalArgumentException("所选会员卡不存在"));
        if (!memberIdMatches(card.getMemberId(), memberId)) {
            throw new IllegalArgumentException("所选会员卡不属于该会员");
        }
        return performCheckIn(member, card, token);
    }

    /**
     * 打卡规则：
     * 1. 会员必须正常，卡必须正常且在有效期内，次卡剩余次数必须大于 0；
     * 2. 每位会员每天最多成功打卡一次，跨卡也不能重复打卡；
     * 3. 次卡先按条件扣减次数，再保存打卡记录，两步在同一个事务里，任何一步失败都回滚；
     * 4. 同一请求令牌重复提交直接返回第一次的打卡结果，不会重复扣次。
     */
    private CheckIn performCheckIn(Member member, MemberCard card, String token) {
        if (!Boolean.TRUE.equals(member.getActive())) {
            throw new IllegalArgumentException("会员已停用，不能打卡");
        }

        LocalDate today = BusinessTime.today();
        LocalDateTime now = BusinessTime.now();

        if ("已停用".equals(card.getStatus())) {
            throw new IllegalArgumentException("会员卡已停用，不能打卡");
        }
        if (today.isBefore(card.getStartDate())) {
            throw new IllegalArgumentException("会员卡尚未生效，开始日期为" + card.getStartDate());
        }
        if (today.isAfter(card.getEndDate())) {
            throw new IllegalArgumentException("会员卡已过期，到期日为" + card.getEndDate());
        }
        if ("次卡".equals(card.getCardKind())
                && (card.getRemainingUses() == null || card.getRemainingUses() <= 0)) {
            throw new IllegalArgumentException("次卡剩余次数为 0，请先续费");
        }
        if (!"正常".equals(card.getStatus())) {
            throw new IllegalArgumentException("会员卡状态为" + card.getStatus() + "，不能打卡");
        }

        // 每位会员每天最多成功打卡一次，不区分卡种和卡；数据库还有唯一索引兜底
        CheckIn todayExisting = checkInRepository.findByMemberIdAndDate(member.getId(), today).orElse(null);
        if (todayExisting != null) {
            throw new IllegalArgumentException("该会员今天已经打过卡，请勿重复打卡");
        }

        Integer remainingUsesAfter = null;
        if ("次卡".equals(card.getCardKind())) {
            // 条件更新：只有剩余次数大于 0 且状态正常时才扣 1 次，防止并发扣成负数
            int rows = memberCardRepository.decrementRemainingUses(card.getId());
            if (rows != 1) {
                throw new IllegalArgumentException("次卡剩余次数为 0，请先续费");
            }
            MemberCard updated = memberCardRepository.findById(card.getId())
                    .orElseThrow(() -> new IllegalStateException("读取扣减后的会员卡失败"));
            remainingUsesAfter = updated.getRemainingUses();
            if (remainingUsesAfter != null && remainingUsesAfter == 0) {
                memberCardRepository.updateStatus(card.getId(), "已用完");
            }
        }

        CheckIn checkIn = new CheckIn();
        checkIn.setCardId(card.getId());
        checkIn.setMemberId(member.getId());
        checkIn.setCheckInTime(now);
        checkIn.setCheckInDate(today);
        checkIn.setDayKey(member.getId() + ":" + today);
        checkIn.setRemainingUsesAfter(remainingUsesAfter);
        checkIn.setRequestToken(token);

        long id;
        try {
            id = checkInRepository.insert(checkIn);
        } catch (DuplicateKeyException e) {
            // 并发提交时由唯一索引拦截；抛出运行时异常让上面的扣次一起回滚
            throw new IllegalArgumentException("该会员今天已经打过卡，请勿重复打卡");
        }
        return checkInRepository.findById(id)
                .orElseThrow(() -> new IllegalStateException("读取新打卡记录失败"));
    }

    /**
     * 打卡页展示用：判断会员今天是否已经成功打卡。
     */
    public boolean hasCheckedInToday(long memberId) {
        return checkInRepository.findByMemberIdAndDate(memberId, BusinessTime.today()).isPresent();
    }

    private String normalizeToken(String requestToken) {
        String token = requestToken == null || requestToken.isBlank()
                ? CodeGenerator.requestToken()
                : requestToken.trim();
        if (token.length() > 64) {
            throw new IllegalArgumentException("请求令牌过长");
        }
        return token;
    }

    private boolean memberIdMatches(Long cardMemberId, long memberId) {
        return cardMemberId != null && cardMemberId.longValue() == memberId;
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

    /**
     * 工作台今日到店人数：按会员去重，同一会员当天只算 1 人。
     */
    public int countTodayVisits() {
        return checkInRepository.countDistinctMembersByDate(BusinessTime.today());
    }

    public List<CheckIn> listRecent(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 50);
        return checkInRepository.findRecent(safeLimit);
    }

    public List<CheckIn> searchRecords(String keyword, LocalDate date, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);
        return checkInRepository.searchPage(keyword, date, safeSize, (safePage - 1) * safeSize);
    }

    public int countRecords(String keyword, LocalDate date) {
        return checkInRepository.count(keyword, date);
    }
}