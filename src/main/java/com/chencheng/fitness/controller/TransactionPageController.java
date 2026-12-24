package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.TransactionRecord;
import com.chencheng.fitness.service.TransactionService;
import com.chencheng.fitness.support.Money;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
@RequestMapping("/records/transactions")
public class TransactionPageController {

    private static final int PAGE_SIZE = 10;

    private final TransactionService transactionService;

    public TransactionPageController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "type", required = false, defaultValue = "") String type,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();
        String normalizedType = type == null ? "" : type.trim();
        if (!normalizedType.equals("办卡") && !normalizedType.equals("续费")) {
            normalizedType = "";
        }

        int totalItems = transactionService.count(trimmedKeyword, normalizedType);
        int totalPages = Math.max(1, (totalItems + PAGE_SIZE - 1) / PAGE_SIZE);
        int currentPage = Math.min(Math.max(page, 1), totalPages);
        List<TransactionRecord> records = transactionService.search(
                trimmedKeyword, normalizedType, currentPage, PAGE_SIZE);

        model.addAttribute("records", records);
        model.addAttribute("keyword", trimmedKeyword);
        model.addAttribute("type", normalizedType);
        model.addAttribute("page", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("pageSize", PAGE_SIZE);
        model.addAttribute("hasPrevious", currentPage > 1);
        model.addAttribute("hasNext", currentPage < totalPages);

        model.addAttribute("issueCount", transactionService.count("", "办卡"));
        model.addAttribute("renewCount", transactionService.count("", "续费"));
        model.addAttribute("totalCount", transactionService.count("", ""));
        model.addAttribute("issueAmountYuan", Money.formatCents(transactionService.sumAmountCents("办卡")));
        model.addAttribute("renewAmountYuan", Money.formatCents(transactionService.sumAmountCents("续费")));
        model.addAttribute("totalAmountYuan", Money.formatCents(transactionService.sumAmountCents("")));
        model.addAttribute("monthAmountYuan", Money.formatCents(transactionService.sumCurrentMonthIncomeCents()));
        return "transactions/list";
    }
}