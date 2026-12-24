package com.chencheng.fitness.controller;

import com.chencheng.fitness.service.DashboardService;
import com.chencheng.fitness.support.Money;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final DashboardService dashboardService;

    public HomeController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("todayVisits", dashboardService.countTodayVisits());
        model.addAttribute("validMembers", dashboardService.countValidMembers());
        model.addAttribute("expiringMembers", dashboardService.countExpiringMembers());
        model.addAttribute("expiringDays", dashboardService.getExpiringDays());
        model.addAttribute("monthIncomeYuan", Money.formatCents(dashboardService.sumCurrentMonthIncomeCents()));
        model.addAttribute("recentCheckIns", dashboardService.listRecentCheckIns(8));
        model.addAttribute("expiringCards", dashboardService.listExpiringMembers(6));
        return "index";
    }
}