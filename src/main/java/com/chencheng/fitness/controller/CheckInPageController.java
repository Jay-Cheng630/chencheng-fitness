package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
import com.chencheng.fitness.support.BusinessTime;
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

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

@Controller
@RequestMapping("/check-in")
public class CheckInPageController {

    private static final String FORM_TOKEN = "checkInFormToken";
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final MemberService memberService;
    private final MemberCardService memberCardService;
    private final CheckInService checkInService;

    public CheckInPageController(MemberService memberService,
                                 MemberCardService memberCardService,
                                 CheckInService checkInService) {
        this.memberService = memberService;
        this.memberCardService = memberCardService;
        this.checkInService = checkInService;
    }

    /**
     * 到店打卡页：输入手机号或会员编号查找会员，展示会员信息和会员卡。
     */
    @GetMapping
    public String index(@RequestParam(value = "keyword", required = false) String keyword,
                        HttpSession session,
                        Model model) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();
        model.addAttribute("keyword", trimmedKeyword);
        if (trimmedKeyword.isEmpty()) {
            return "check-in/index";
        }

        Optional<Member> found = memberService.findByPhoneOrMemberNumber(trimmedKeyword);
        if (found.isEmpty()) {
            model.addAttribute("error", "没有找到该会员，请检查手机号或会员编号");
            return "check-in/index";
        }
        return renderMemberPage(found.get(), session, model);
    }

    /**
     * 确认打卡：Session 一次性令牌防重复点击，业务校验和扣次在 CheckInService 中完成。
     */
    @PostMapping
    public String submit(@RequestParam("memberId") long memberId,
                         @RequestParam(value = "cardId", required = false) Long cardId,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         @RequestParam(value = "keyword", required = false, defaultValue = "") String keyword,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();

        if (!tokenMatches(session, FORM_TOKEN, formToken)) {
            redirectAttributes.addFlashAttribute("error", "请勿重复提交打卡");
            if (!trimmedKeyword.isEmpty()) {
                redirectAttributes.addAttribute("keyword", trimmedKeyword);
            }
            return "redirect:/check-in";
        }

        try {
            CheckIn checkIn = checkInService.checkInForMember(memberId, cardId, formToken);
            Member member = memberService.getMember(memberId);
            MemberCard card = memberCardService.getCard(checkIn.getCardId());
            session.removeAttribute(FORM_TOKEN);

            redirectAttributes.addFlashAttribute("resultName", member.getName());
            redirectAttributes.addFlashAttribute("resultTime", TIME_FORMAT.format(checkIn.getCheckInTime()));
            redirectAttributes.addFlashAttribute("resultCard", card.getCardTypeName() + "（" + card.getCardNumber() + "）");
            String remainingText = "次卡".equals(card.getCardKind())
                    ? checkIn.getRemainingUsesAfter() + " 次"
                    : "不限次";
            redirectAttributes.addFlashAttribute("resultRemaining", remainingText);
            redirectAttributes.addAttribute("keyword", member.getPhone());
            return "redirect:/check-in";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("keyword", trimmedKeyword);
            try {
                return renderMemberPage(memberService.getMember(memberId), session, model);
            } catch (NoSuchElementException notFound) {
                redirectAttributes.addFlashAttribute("error", "会员不存在");
                return "redirect:/check-in";
            }
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
            return "redirect:/check-in";
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("error", "该会员今天已经打过卡，请勿重复打卡");
            model.addAttribute("keyword", trimmedKeyword);
            try {
                return renderMemberPage(memberService.getMember(memberId), session, model);
            } catch (NoSuchElementException notFound) {
                redirectAttributes.addFlashAttribute("error", "会员不存在");
                return "redirect:/check-in";
            }
        }
    }

    private String renderMemberPage(Member member, HttpSession session, Model model) {
        List<MemberCard> cards = memberCardService.listCardsByMember(member.getId());
        boolean memberActive = Boolean.TRUE.equals(member.getActive());
        boolean checkedToday = checkInService.hasCheckedInToday(member.getId());
        LocalDate today = BusinessTime.today();

        Map<Long, String> cardHints = new LinkedHashMap<>();
        Long defaultCardId = null;
        for (MemberCard card : cards) {
            String hint = unavailableReason(card, memberActive, checkedToday, today);
            cardHints.put(card.getId(), hint);
            if (hint.isEmpty() && defaultCardId == null) {
                defaultCardId = card.getId();
            }
        }

        String token = CodeGenerator.requestToken();
        session.setAttribute(FORM_TOKEN, token);

        model.addAttribute("member", member);
        model.addAttribute("cards", cards);
        model.addAttribute("cardHints", cardHints);
        model.addAttribute("defaultCardId", defaultCardId);
        model.addAttribute("memberActive", memberActive);
        model.addAttribute("checkedToday", checkedToday);
        model.addAttribute("canCheckIn", defaultCardId != null);
        model.addAttribute("formToken", token);
        return "check-in/index";
    }

    private String unavailableReason(MemberCard card, boolean memberActive, boolean checkedToday, LocalDate today) {
        if (!memberActive) {
            return "会员已停用";
        }
        if ("已停用".equals(card.getStatus())) {
            return "会员卡已停用";
        }
        if (today.isBefore(card.getStartDate())) {
            return "未生效";
        }
        if (today.isAfter(card.getEndDate())) {
            return "已过期";
        }
        if ("次卡".equals(card.getCardKind())
                && (card.getRemainingUses() == null || card.getRemainingUses() <= 0)) {
            return "剩余次数为 0";
        }
        if (!"正常".equals(card.getStatus())) {
            return "状态为" + card.getStatus();
        }
        if (checkedToday) {
            return "今日已打卡";
        }
        return "";
    }

    private boolean tokenMatches(HttpSession session, String key, String formToken) {
        Object savedToken = session.getAttribute(key);
        return savedToken != null && formToken != null && savedToken.equals(formToken);
    }
}