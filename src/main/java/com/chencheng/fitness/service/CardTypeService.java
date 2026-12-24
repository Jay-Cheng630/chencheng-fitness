package com.chencheng.fitness.service;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.repository.CardTypeRepository;
import com.chencheng.fitness.support.Money;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class CardTypeService {

    private final CardTypeRepository cardTypeRepository;

    public CardTypeService(CardTypeRepository cardTypeRepository) {
        this.cardTypeRepository = cardTypeRepository;
    }

    public CardType createCardType(String name, String kind, String price, Integer validDays, Integer totalUses) {
        String trimmedName = validateName(name);
        if (cardTypeRepository.findByName(trimmedName).isPresent()) {
            throw new IllegalArgumentException("卡种名称已存在");
        }
        CardType cardType = new CardType();
        cardType.setName(trimmedName);
        cardType.setKind(validateKind(kind));
        cardType.setPriceCents(Money.parseYuanToCents(price));
        cardType.setValidDays(validateValidDays(validDays));
        cardType.setTotalUses(validateTotalUses(cardType.getKind(), totalUses));
        cardType.setActive(true);
        long id = cardTypeRepository.insert(cardType);
        return getCardType(id);
    }

    public CardType updateCardType(long id, String name, String kind, String price, Integer validDays, Integer totalUses) {
        CardType existing = getCardType(id);
        String trimmedName = validateName(name);
        if (cardTypeRepository.existsByNameExcludingId(trimmedName, id)) {
            throw new IllegalArgumentException("卡种名称已存在");
        }
        existing.setName(trimmedName);
        existing.setKind(validateKind(kind));
        existing.setPriceCents(Money.parseYuanToCents(price));
        existing.setValidDays(validateValidDays(validDays));
        existing.setTotalUses(validateTotalUses(existing.getKind(), totalUses));
        int rows = cardTypeRepository.update(existing);
        if (rows != 1) {
            throw new IllegalStateException("更新卡种失败");
        }
        return getCardType(id);
    }

    public CardType getCardType(long id) {
        return cardTypeRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("卡种不存在"));
    }

    public List<CardType> listAll() {
        return cardTypeRepository.findAll();
    }

    public List<CardType> listActive() {
        return cardTypeRepository.findActive();
    }

    public CardType toggleActive(long id) {
        CardType cardType = getCardType(id);
        int rows = cardTypeRepository.updateActive(id, !Boolean.TRUE.equals(cardType.getActive()));
        if (rows != 1) {
            throw new IllegalStateException("更新卡种状态失败");
        }
        return getCardType(id);
    }

    private String validateName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("请填写卡种名称");
        }
        if (trimmed.length() > 50) {
            throw new IllegalArgumentException("卡种名称不能超过50个字");
        }
        return trimmed;
    }

    private String validateKind(String kind) {
        String trimmed = kind == null ? "" : kind.trim();
        if (!trimmed.equals("期限卡") && !trimmed.equals("次卡")) {
            throw new IllegalArgumentException("卡种类型只能是期限卡或次卡");
        }
        return trimmed;
    }

    private int validateValidDays(Integer validDays) {
        if (validDays == null || validDays <= 0) {
            throw new IllegalArgumentException("有效天数必须是大于0的整数");
        }
        return validDays;
    }

    private Integer validateTotalUses(String kind, Integer totalUses) {
        if (kind.equals("期限卡")) {
            return null;
        }
        if (totalUses == null || totalUses <= 0) {
            throw new IllegalArgumentException("次卡必须填写大于0的总次数");
        }
        return totalUses;
    }
}