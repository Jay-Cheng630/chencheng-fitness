package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.service.CardTypeService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/card-types")
public class CardTypeController {

    private final CardTypeService cardTypeService;

    public CardTypeController(CardTypeService cardTypeService) {
        this.cardTypeService = cardTypeService;
    }

    @GetMapping
    public List<CardType> list(@RequestParam(value = "activeOnly", defaultValue = "false") boolean activeOnly) {
        return activeOnly ? cardTypeService.listActive() : cardTypeService.listAll();
    }

    @GetMapping("/{id}")
    public CardType detail(@PathVariable("id") long id) {
        return cardTypeService.getCardType(id);
    }

    @PostMapping
    public CardType create(@RequestParam("name") String name,
                           @RequestParam("kind") String kind,
                           @RequestParam("price") String price,
                           @RequestParam("validDays") Integer validDays,
                           @RequestParam(value = "totalUses", required = false) Integer totalUses) {
        return cardTypeService.createCardType(name, kind, price, validDays, totalUses);
    }

    @PostMapping("/{id}")
    public CardType update(@PathVariable("id") long id,
                           @RequestParam("name") String name,
                           @RequestParam("kind") String kind,
                           @RequestParam("price") String price,
                           @RequestParam("validDays") Integer validDays,
                           @RequestParam(value = "totalUses", required = false) Integer totalUses) {
        return cardTypeService.updateCardType(id, name, kind, price, validDays, totalUses);
    }

    @PostMapping("/{id}/toggle")
    public CardType toggle(@PathVariable("id") long id) {
        return cardTypeService.toggleActive(id);
    }
}