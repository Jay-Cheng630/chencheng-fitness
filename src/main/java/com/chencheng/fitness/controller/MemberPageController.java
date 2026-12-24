package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.CheckIn;
import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.model.MemberCard;
import com.chencheng.fitness.service.CheckInService;
import com.chencheng.fitness.service.MemberCardService;
import com.chencheng.fitness.service.MemberService;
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
import java.util.NoSuchElementException;

@Controller
@RequestMapping("/members")
public class MemberPageController {

    private static final int PAGE_SIZE = 5;
    private static final String CREATE_TOKEN = "memberCreateToken";
    private static final String EDIT_TOKEN_PREFIX = "memberEditToken_";
    private static final String TOGGLE_TOKEN_PREFIX = "memberToggleToken_";

    private final MemberService memberService;
    private final MemberCardService memberCardService;
    private final CheckInService checkInService;

    public MemberPageController(MemberService memberService,
                                MemberCardService memberCardService,
                                CheckInService checkInService) {
        this.memberService = memberService;
        this.memberCardService = memberCardService;
        this.checkInService = checkInService;
    }

    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "page", defaultValue = "1") int page,
                       Model model) {
        String trimmedKeyword = keyword == null ? "" : keyword.trim();
        int totalItems = memberService.countMembers(trimmedKeyword);
        int totalPages = Math.max(1, (totalItems + PAGE_SIZE - 1) / PAGE_SIZE);
        int currentPage = Math.min(Math.max(page, 1), totalPages);
        List<Member> members = memberService.searchMembers(trimmedKeyword, currentPage, PAGE_SIZE);

        model.addAttribute("members", members);
        model.addAttribute("keyword", trimmedKeyword);
        model.addAttribute("page", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalItems", totalItems);
        model.addAttribute("pageSize", PAGE_SIZE);
        model.addAttribute("hasPrevious", currentPage > 1);
        model.addAttribute("hasNext", currentPage < totalPages);
        return "members/list";
    }

    @GetMapping("/new")
    public String createForm(HttpSession session, Model model) {
        String token = CodeGenerator.requestToken();
        session.setAttribute(CREATE_TOKEN, token);

        Member member = new Member();
        member.setName("");
        member.setPhone("");
        member.setGender("");
        member.setNote("");
        model.addAttribute("member", member);
        model.addAttribute("formToken", token);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/members");
        return "members/form";
    }

    @PostMapping
    public String create(@RequestParam("name") String name,
                         @RequestParam("phone") String phone,
                         @RequestParam(value = "gender", required = false, defaultValue = "") String gender,
                         @RequestParam(value = "note", required = false, defaultValue = "") String note,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        if (!tokenMatches(session, CREATE_TOKEN, formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/members";
        }

        try {
            Member member = memberService.createMember(name, phone, gender, note);
            session.removeAttribute(CREATE_TOKEN);
            redirectAttributes.addFlashAttribute("message", "会员资料已保存");
            return "redirect:/members/" + member.getId();
        } catch (IllegalArgumentException e) {
            return showCreateFormAgain(model, name, phone, gender, note, formToken, e.getMessage());
        } catch (DataIntegrityViolationException e) {
            return showCreateFormAgain(model, name, phone, gender, note, formToken, "该手机号已经登记");
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") long id,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        try {
            Member member = memberService.getMember(id);
            List<MemberCard> cards = memberCardService.listCardsByMember(id);
            List<CheckIn> checkIns = checkInService.listByMember(id);

            Map<Long, MemberCard> cardMap = new HashMap<>();
            for (MemberCard card : cards) {
                cardMap.put(card.getId(), card);
            }

            String toggleToken = CodeGenerator.requestToken();
            session.setAttribute(TOGGLE_TOKEN_PREFIX + id, toggleToken);

            model.addAttribute("member", member);
            model.addAttribute("cards", cards);
            model.addAttribute("checkIns", checkIns);
            model.addAttribute("cardMap", cardMap);
            model.addAttribute("toggleToken", toggleToken);
            return "members/detail";
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "会员不存在");
            return "redirect:/members";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable("id") long id,
                           HttpSession session,
                           Model model,
                           RedirectAttributes redirectAttributes) {
        try {
            Member member = memberService.getMember(id);
            String token = CodeGenerator.requestToken();
            session.setAttribute(EDIT_TOKEN_PREFIX + id, token);

            model.addAttribute("member", member);
            model.addAttribute("formToken", token);
            model.addAttribute("mode", "edit");
            model.addAttribute("formAction", "/members/" + id);
            return "members/form";
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "会员不存在");
            return "redirect:/members";
        }
    }

    @PostMapping("/{id}")
    public String update(@PathVariable("id") long id,
                         @RequestParam("name") String name,
                         @RequestParam("phone") String phone,
                         @RequestParam(value = "gender", required = false, defaultValue = "") String gender,
                         @RequestParam(value = "note", required = false, defaultValue = "") String note,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         Model model,
                         RedirectAttributes redirectAttributes) {
        String tokenKey = EDIT_TOKEN_PREFIX + id;
        if (!tokenMatches(session, tokenKey, formToken)) {
            redirectAttributes.addFlashAttribute("error", "表单已经提交过，请勿重复提交");
            return "redirect:/members/" + id;
        }

        Member existing;
        try {
            existing = memberService.getMember(id);
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "会员不存在");
            return "redirect:/members";
        }

        try {
            memberService.updateMember(id, name, phone, gender, note);
            session.removeAttribute(tokenKey);
            redirectAttributes.addFlashAttribute("message", "会员资料已保存");
            return "redirect:/members/" + id;
        } catch (IllegalArgumentException e) {
            return showEditFormAgain(model, existing, name, phone, gender, note, formToken, e.getMessage());
        } catch (DataIntegrityViolationException e) {
            return showEditFormAgain(model, existing, name, phone, gender, note, formToken, "该手机号已经登记");
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "会员不存在");
            return "redirect:/members";
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable("id") long id,
                         @RequestParam(value = "formToken", required = false) String formToken,
                         HttpSession session,
                         RedirectAttributes redirectAttributes) {
        String tokenKey = TOGGLE_TOKEN_PREFIX + id;
        if (!tokenMatches(session, tokenKey, formToken)) {
            redirectAttributes.addFlashAttribute("error", "请勿重复提交操作");
            return "redirect:/members/" + id;
        }

        try {
            Member member = memberService.toggleActive(id);
            session.removeAttribute(tokenKey);
            redirectAttributes.addFlashAttribute("message",
                    Boolean.TRUE.equals(member.getActive()) ? "会员已恢复" : "会员已停用");
            return "redirect:/members/" + id;
        } catch (NoSuchElementException e) {
            redirectAttributes.addFlashAttribute("error", "会员不存在");
            return "redirect:/members";
        }
    }

    private boolean tokenMatches(HttpSession session, String key, String formToken) {
        Object savedToken = session.getAttribute(key);
        return savedToken != null && formToken != null && savedToken.equals(formToken);
    }

    private String showCreateFormAgain(Model model, String name, String phone, String gender,
                                       String note, String formToken, String error) {
        Member member = new Member();
        member.setName(name);
        member.setPhone(phone);
        member.setGender(gender);
        member.setNote(note);
        model.addAttribute("member", member);
        model.addAttribute("formToken", formToken);
        model.addAttribute("mode", "create");
        model.addAttribute("formAction", "/members");
        model.addAttribute("error", error);
        return "members/form";
    }

    private String showEditFormAgain(Model model, Member existing, String name, String phone,
                                     String gender, String note, String formToken, String error) {
        existing.setName(name);
        existing.setPhone(phone);
        existing.setGender(gender);
        existing.setNote(note);
        model.addAttribute("member", existing);
        model.addAttribute("formToken", formToken);
        model.addAttribute("mode", "edit");
        model.addAttribute("formAction", "/members/" + existing.getId());
        model.addAttribute("error", error);
        return "members/form";
    }
}