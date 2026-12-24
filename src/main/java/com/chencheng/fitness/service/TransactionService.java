package com.chencheng.fitness.service;

import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.repository.TransactionRepository;
import org.springframework.stereotype.Service;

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
}