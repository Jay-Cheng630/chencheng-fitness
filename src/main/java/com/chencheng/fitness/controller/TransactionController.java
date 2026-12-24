package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.service.TransactionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public List<TransactionRecord> list(@RequestParam(value = "memberId", required = false) Long memberId) {
        if (memberId == null) {
            return transactionService.listAll();
        }
        return transactionService.listByMember(memberId);
    }

    @GetMapping("/{id}")
    public TransactionRecord detail(@PathVariable("id") long id) {
        return transactionService.getTransaction(id);
    }
}