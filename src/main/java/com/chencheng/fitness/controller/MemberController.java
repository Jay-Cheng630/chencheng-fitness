package com.chencheng.fitness.controller;

import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.service.MemberService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/members")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public List<Member> list(@RequestParam(value = "keyword", required = false) String keyword) {
        return memberService.searchMembers(keyword);
    }

    @GetMapping("/{id}")
    public Member detail(@PathVariable("id") long id) {
        return memberService.getMember(id);
    }

    @PostMapping
    public Member create(@RequestParam("name") String name,
                         @RequestParam("phone") String phone,
                         @RequestParam(value = "gender", required = false, defaultValue = "") String gender,
                         @RequestParam(value = "note", required = false, defaultValue = "") String note) {
        return memberService.createMember(name, phone, gender, note);
    }

    @PostMapping("/{id}/toggle")
    public Member toggle(@PathVariable("id") long id) {
        return memberService.toggleActive(id);
    }
}