package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.service.CheckInService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@Controller
@RequestMapping("/records/check-ins")
public class CheckInRecordPageController {

    private static final int PAGE_SIZE = 10;

    private final CheckInService checkInService;

    public CheckInRecordPageController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "date", required = false) String dateText,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();
        LocalDate checkDate = parseDate(dateText);

        int totalItems = checkInService.countRecords(trimmedKeyword, checkDate);
        int totalPages = Math.max(1, (totalItems + PAGE_SIZE - 1) / PAGE_SIZE);
        int currentPage = Math.min(Math.max(page, 1), totalPages);
        List<CheckIn> records = checkInService.searchRecords(
                trimmedKeyword, checkDate, currentPage, PAGE_SIZE);

        model.addAttribute("records", records);
        model.addAttribute("keyword", trimmedKeyword);
        model.addAttribute("date", checkDate == null ? "" : checkDate.toString());
        model.addAttribute("page", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("pageSize", PAGE_SIZE);
        model.addAttribute("hasPrevious", currentPage > 1);
        model.addAttribute("hasNext", currentPage < totalPages);
        return "check-ins/list";
    }

    private LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}