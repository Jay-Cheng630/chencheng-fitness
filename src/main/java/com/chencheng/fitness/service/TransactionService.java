package com.chencheng.fitness.service;

import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.repository.TransactionRepository;
import com.chencheng.fitness.support.BusinessTime;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public TransactionRecord getTransaction(long id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("交易记录不存在"));
    }

    public List<TransactionRecord> listByMember(long memberId) {
        return transactionRepository.findByMemberId(memberId);
    }

    public List<TransactionRecord> listAll() {
        return transactionRepository.findAll();
    }

    public List<TransactionRecord> search(String keyword, String transactionType, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 100);
        return transactionRepository.searchPage(keyword, transactionType, safeSize, (safePage - 1) * safeSize);
    }

    public int count(String keyword, String transactionType) {
        return transactionRepository.count(keyword, transactionType);
    }

    public long sumAmountCents(String transactionType) {
        return transactionRepository.sumAmountCents(transactionType);
    }

    /**
     * 本月办卡和续费登记的实收合计：从本月 1 日 00:00（含）到下月 1 日 00:00（不含）。
     */
    public long sumCurrentMonthIncomeCents() {
        LocalDate today = BusinessTime.today();
        LocalDateTime monthStart = today.withDayOfMonth(1).atStartOfDay();
        LocalDateTime nextMonthStart = monthStart.plusMonths(1);
        return transactionRepository.sumAmountCentsBetween(monthStart, nextMonthStart);
    }

    public int totalPages(int count, int pageSize) {
        if (count <= 0) {
            return 1;
        }
        return (count + pageSize - 1) / pageSize;
    }
}