package com.chencheng.fitness.service;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.repository.CheckInRepository;
import com.chencheng.fitness.repository.MemberCardRepository;
import com.chencheng.fitness.support.BusinessTime;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

/**
 * 工作台统计：所有数字都从数据库实时查询，不在页面写死。
 */
@Service
public class DashboardService {

    private static final int EXPIRING_DAYS = 7;

    private final CheckInRepository checkInRepository;
    private final MemberCardRepository memberCardRepository;
    private final TransactionService transactionService;

    public DashboardService(CheckInRepository checkInRepository,
                            MemberCardRepository memberCardRepository,
                            TransactionService transactionService) {
        this.checkInRepository = checkInRepository;
        this.memberCardRepository = memberCardRepository;
        this.transactionService = transactionService;
    }

    public int countTodayVisits() {
        return checkInRepository.countDistinctMembersByDate(BusinessTime.today());
    }

    public int countValidMembers() {
        return memberCardRepository.countValidMembers(BusinessTime.today());
    }

    public int countExpiringMembers() {
        LocalDate today = BusinessTime.today();
        return memberCardRepository.countExpiringMembers(today, today.plusDays(EXPIRING_DAYS));
    }

    public int getExpiringDays() {
        return EXPIRING_DAYS;
    }

    public List<MemberCard> listExpiringMembers(int limit) {
        LocalDate today = BusinessTime.today();
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        return memberCardRepository.findExpiringMembers(today, today.plusDays(EXPIRING_DAYS), safeLimit);
    }

    public List<CheckIn> listRecentCheckIns(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 20);
        return checkInRepository.findRecent(safeLimit);
    }

    public long sumCurrentMonthIncomeCents() {
        return transactionService.sumCurrentMonthIncomeCents();
    }
}