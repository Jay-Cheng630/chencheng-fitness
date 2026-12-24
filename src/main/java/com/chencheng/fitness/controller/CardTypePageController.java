package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.support.CodeGenerator;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/card-types")
public class CardTypePageController {

    private static final String CREATE_TOKEN = "cardTypeCreateToken";
    private static final String EDIT_TOKEN_PREFIX = "cardTypeEditToken_";
    private static final String TOGGLE_TOKEN_PREFIX = "cardTypeToggleToken_";

    private final CardTypeService cardTypeService;

    public CardTypePageController(CardTypeService cardTypeService) {
        this.cardTypeService = cardTypeService;
    }

    @GetMapping
    public String list(HttpSession session, Model model) {
        List<CardType> cardTypes = cardTypeService.listAll();
        Map<Long, String> toggleTokens = new HashMap<>();
        for (CardType cardType : cardTypes) {
            String token = CodeGenerator.requestToken();
            session.setAttribute(TOGGLE_TOKEN_PREFIX + cardType.getId(), token);
            toggleTokens.put(cardType.getId(), token);
        }
        model.addAttribute("cardTypes", cardTypes);
        model.addAttribute("toggleTokens", toggleTokens);
        return "card-types/list";
    }

    @GetMapping("/new")
    public String createForm(HttpSession session, Model model) {
        String token = CodeGenerator.requestToken();
        session.setAttribute(CREATE_TOKEN, token);

        CardType cardType = new CardType();
        cardType.setName("");
        cardType.setKind("期限卡");
        cardType.setPriceCents(null);
        cardType.setValidDays(30);
        cardType.setTotalUses(null);
        cardType.setActive(true);

        model.addAttribute("cardType", cardType);
        model.addAttribute("priceYuan", "");
        model.addAttribute("validDaysValue", 30);
        model.addAttribute("totalUsesValue", "");
        model.addAttribute("formToken", token);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/card-types");
        return "card-types/form";
    }

    @PostMapping
    public String create(@RequestParam("name") String name,
                         @RequestParam("kind") String kind,
                         @RequestParam(value = "priceYuan", required = false, defaultValue = "") String priceYuan,
                         @RequestParam(value = "validDays", required = false) Integer validDays,
                         @RequestParam(value = "totalUses", required = false) Integer totalUses,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (!tokenMatches(session, CREATE_TOKEN, formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/card-types";
        }
        try {
            cardTypeService.createCardType(name, kind, priceYuan, validDays, totalUses);
            session.removeAttribute(CREATE_TOKEN);
            redirectAttributes.addFlashAttribute("message", "卡种已保存");
            return "redirect:/card-types";
        } catch (IllegalArgumentException e) {
            return showCreateFormAgain(model, name, kind, priceYuan, validDays, totalUses, formToken, e.getMessage());
        } catch (DataIntegrityViolationException e) {
            return showCreateFormAgain(model, name, kind, priceYuan, validDays, totalUses, formToken, "卡种名称已存在");
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, HttpSession session, Model model) {
        CardType cardType = cardTypeService.getCardType(id);
        String token = CodeGenerator.requestToken();
        session.setAttribute(EDIT_TOKEN_PREFIX + id, token);

        model.addAttribute("cardType", cardType);
        model.addAttribute("priceYuan", cardType.getPriceYuan());
        model.addAttribute("validDaysValue", cardType.getValidDays());
        model.addAttribute("totalUsesValue", cardType.getTotalUses());
        model.addAttribute("formToken", token);
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/card-types/" + id);
        return "card-types/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable long id,
                         @RequestParam("name") String name,
                         @RequestParam("kind") String kind,
                         @RequestParam(value = "priceYuan", required = false, defaultValue = "") String priceYuan,
                         @RequestParam(value = "validDays", required = false) Integer validDays,
                         @RequestParam(value = "totalUses", required = false) Integer totalUses,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (!tokenMatches(session, EDIT_TOKEN_PREFIX + id, formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/card-types";
        }
        try {
            cardTypeService.updateCardType(id, name, kind, priceYuan, validDays, totalUses);
            session.removeAttribute(EDIT_TOKEN_PREFIX + id);
            redirectAttributes.addFlashAttribute("message", "卡种资料已修改");
            return "redirect:/card-types";
        } catch (IllegalArgumentException e) {
            return showEditFormAgain(model, id, name, kind, priceYuan, validDays, totalUses, formToken, e.getMessage());
        } catch (DataIntegrityViolationException e) {
            return showEditFormAgain(model, id, name, kind, priceYuan, validDays, totalUses, formToken, "卡种名称已存在");
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable long id,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         RedirectAttributes redirectAttributes) {
        if (!tokenMatches(session, TOGGLE_TOKEN_PREFIX + id, formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/card-types";
        }
        CardType updated = cardTypeService.toggleActive(id);
        session.removeAttribute(TOGGLE_TOKEN_PREFIX + id);
        redirectAttributes.addFlashAttribute("message",
                Boolean.TRUE.equals(updated.getActive()) ? "卡种已恢复" : "卡种已停用");
        return "redirect:/card-types";
    }

    private String showCreateFormAgain(Model model, String name, String kind, String priceYuan,
                                       Integer validDays, Integer totalUses, String token, String error) {
        CardType cardType = new CardType();
        cardType.setName(name);
        cardType.setKind(kind);
        cardType.setActive(true);
        model.addAttribute("cardType", cardType);
        model.addAttribute("priceYuan", priceYuan);
        model.addAttribute("validDaysValue", validDays);
        model.addAttribute("totalUsesValue", totalUses);
        model.addAttribute("formToken", token);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/card-types");
        model.addAttribute("error", error);
        return "card-types/form";
    }

    private String showEditFormAgain(Model model, long id, String name, String kind, String priceYuan,
                                     Integer validDays, Integer totalUses, String token, String error) {
        CardType cardType = new CardType();
        cardType.setId(id);
        cardType.setName(name);
        cardType.setKind(kind);
        model.addAttribute("cardType", cardType);
        model.addAttribute("priceYuan", priceYuan);
        model.addAttribute("validDaysValue", validDays);
        model.addAttribute("totalUsesValue", totalUses);
        model.addAttribute("formToken", token);
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/card-types/" + id);
        model.addAttribute("error", error);
        return "card-types/form";
    }

    private boolean tokenMatches(HttpSession session, String key, String formToken) {
        Object saved = session.getAttribute(key);
        return saved instanceof String && saved.equals(formToken);
    }
}