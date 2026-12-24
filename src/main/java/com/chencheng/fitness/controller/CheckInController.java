package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.service.CheckInService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/check-ins")
public class CheckInController {

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    @PostMapping
    public CheckIn checkIn(@RequestParam("cardId") long cardId,
                           @RequestParam(value = "requestToken", required = false) String requestToken) {
        return checkInService.checkIn(cardId, requestToken);
    }

    @GetMapping
    public List<CheckIn> list(@RequestParam(value = "memberId", required = false) Long memberId) {
        if (memberId == null) {
            return checkInService.listAll();
        }
        return checkInService.listByMember(memberId);
    }

    @GetMapping("/{id}")
    public CheckIn detail(@PathVariable("id") long id) {
        return checkInService.getCheckIn(id);
    }
}