package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CardType;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CardTypeService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.support.CodeGenerator;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.NoSuchElementException;

@Controller
@RequestMapping("/purchase")
public class PurchasePageController {

    private static final String PURCHASE_TOKEN = "purchaseFormToken";

    private final MemberService memberService;
    private final CardTypeService cardTypeService;
    private final MemberCardService memberCardService;

    public PurchasePageController(MemberService memberService,
                                  CardTypeService cardTypeService,
                                  MemberCardService memberCardService) {
        this.memberService = memberService;
        this.cardTypeService = cardTypeService;
        this.memberCardService = memberCardService;
    }

    @GetMapping
    public String index(@RequestParam(value = "keyword", required = false) String keyword,
                        @RequestParam(value = "memberId", required = false) Long memberId,
                        @RequestParam(value = "cardId", required = false) Long cardId,
                        HttpSession session,
                        Model model) {
        String token = CodeGenerator.requestToken();
        session.setAttribute(PURCHASE_TOKEN, token);
        String trimmedKeyword = keyword == null ? "" : keyword.trim();

        Member selectedMember = null;
        if (memberId != null) {
            try {
                selectedMember = memberService.getMember(memberId);
            } catch (NoSuchElementException e) {
                model.addAttribute("error", "没有找到这个会员");
            }
        }
        if (selectedMember == null) {
            List<Member> candidates = memberService.searchMembers(trimmedKeyword, 1, 8);
            model.addAttribute("candidates", candidates);
            model.addAttribute("keyword", trimmedKeyword);
        }
        model.addAttribute("selectedMember", selectedMember);
        if (selectedMember != null) {
            model.addAttribute("cards", memberCardService.listCardsByMember(selectedMember.getId()));
            if (cardId != null) {
                for (MemberCard card : memberCardService.listCardsByMember(selectedMember.getId())) {
                    if (card.getId().equals(cardId)) {
                        model.addAttribute("resultCard", card);
                        break;
                    }
                }
            }
        }

        List<CardType> cardTypes = cardTypeService.listActive();
        model.addAttribute("cardTypes", cardTypes);
        model.addAttribute("formToken", token);
        model.addAttribute("amountYuan", amountYuanFor(cardTypes));
        model.addAttribute("selectedCardTypeId", cardTypes.isEmpty() ? null : cardTypes.get(0).getId());
        model.addAttribute("paymentMethod", "现金");
        model.addAttribute("note", "");
        model.addAttribute("confirmed", false);
        return "purchase/index";
    }

    @PostMapping
    public String submit(@RequestParam("memberId") long memberId,
                         @RequestParam("cardTypeId") long cardTypeId,
                         @RequestParam(value = "amountYuan", required = false, defaultValue = "") String amountYuan,
                         @RequestParam(value = "paymentMethod", required = false, defaultValue = "现金") String paymentMethod,
                         @RequestParam(value = "note", required = false, defaultValue = "") String note,
                         @RequestParam(value = "confirmed", required = false, defaultValue = "false") boolean confirmed,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        Object savedToken = session.getAttribute(PURCHASE_TOKEN);
        if (!(savedToken instanceof String) || !savedToken.equals(formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/purchase?memberId=" + memberId;
        }

        boolean hadCard = false;
        try {
            hadCard = !memberCardService.listCardsByMember(memberId).isEmpty();
            MemberCard card = memberCardService.purchase(
                    memberId, cardTypeId, null, amountYuan, paymentMethod, note, formToken, confirmed);
            session.removeAttribute(PURCHASE_TOKEN);
            redirectAttributes.addFlashAttribute("message", hadCard ? "续费成功，会员卡已更新" : "办卡成功，会员卡已生成");
            return "redirect:/purchase?memberId=" + memberId + "&cardId=" + card.getId();
        } catch (IllegalArgumentException e) {
            return showFormAgain(memberId, cardTypeId, amountYuan, paymentMethod, note, confirmed, formToken,
                    e.getMessage(), model);
        } catch (DataIntegrityViolationException e) {
            return showFormAgain(memberId, cardTypeId, amountYuan, paymentMethod, note, confirmed, formToken,
                    "该请求已经提交过，请刷新页面查看结果", model);
        } catch (NoSuchElementException e) {
            return showFormAgain(memberId, cardTypeId, amountYuan, paymentMethod, note, confirmed, formToken,
                    e.getMessage(), model);
        }
    }

    private String showFormAgain(long memberId, long cardTypeId, String amountYuan, String paymentMethod,
                                 String note, boolean confirmed, String formToken, String error, Model model) {
        Member selectedMember = null;
        try {
            selectedMember = memberService.getMember(memberId);
            model.addAttribute("cards", memberCardService.listCardsByMember(memberId));
        } catch (NoSuchElementException e) {
            model.addAttribute("error", "没有找到这个会员");
        }
        if (selectedMember != null) {
            model.addAttribute("selectedMember", selectedMember);
        }
        model.addAttribute("cardTypes", cardTypeService.listActive());
        model.addAttribute("formToken", formToken);
        model.addAttribute("amountYuan", amountYuan);
        model.addAttribute("selectedCardTypeId", cardTypeId);
        model.addAttribute("paymentMethod", paymentMethod);
        model.addAttribute("note", note);
        model.addAttribute("confirmed", confirmed);
        model.addAttribute("error", error);
        return "purchase/index";
    }

    private String amountYuanFor(List<CardType> cardTypes) {
        if (cardTypes.isEmpty()) {
            return "";
        }
        return cardTypes.get(0).getPriceYuan();
    }
}