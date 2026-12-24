package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.MemberCardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

@RestController
@RequestMapping("/api/member-cards")
public class MemberCardController {

    private final MemberCardService memberCardService;

    public MemberCardController(MemberCardService memberCardService) {
        this.memberCardService = memberCardService;
    }

    @GetMapping
    public List<MemberCard> list(@RequestParam(value = "memberId", required = false) Long memberId) {
        if (memberId == null) {
            return memberCardService.listAllCards();
        }
        return memberCardService.listCardsByMember(memberId);
    }

    @GetMapping("/{id}")
    public MemberCard detail(@PathVariable("id") long id) {
        return memberCardService.getCard(id);
    }

    @PostMapping("/purchase")
    public MemberCard purchase(@RequestParam("memberId") long memberId,
                               @RequestParam("cardTypeId") long cardTypeId,
                               @RequestParam(value = "startDate", required = false) String startDate,
                               @RequestParam(value = "amount", required = false) String amount,
                               @RequestParam("paymentMethod") String paymentMethod,
                               @RequestParam(value = "note", required = false, defaultValue = "") String note,
                               @RequestParam(value = "requestToken", required = false) String requestToken,
                               @RequestParam(value = "confirmed", defaultValue = "false") boolean confirmed) {
        LocalDate parsedStartDate = null;
        if (startDate != null && !startDate.isBlank()) {
            try {
                parsedStartDate = LocalDate.parse(startDate.trim());
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("开始日期格式应为 yyyy-MM-dd");
            }
        }
        return memberCardService.purchase(memberId, cardTypeId, parsedStartDate, amount,
                paymentMethod, note, requestToken, confirmed);
    }
}