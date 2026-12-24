package com.chencheng.fitness.service;

import com.chencheng.fitness.model.Member;
import com.chencheng.fitness.repository.MemberRepository;
import com.chencheng.fitness.support.CodeGenerator;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class MemberService {

    private final MemberRepository memberRepository;

    public MemberService(MemberRepository memberRepository) {
        this.memberRepository = memberRepository;
    }

    public Member createMember(String name, String phone, String gender, String note) {
        String trimmedName = name == null ? "" : name.trim();
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("请填写会员姓名");
        }
        if (trimmedName.length() > 50) {
            throw new IllegalArgumentException("会员姓名不能超过50个字");
        }

        String trimmedPhone = phone == null ? "" : phone.trim();
        if (!trimmedPhone.matches("1[3-9]\\d{9}")) {
            throw new IllegalArgumentException("请输入有效的11位手机号");
        }

        String normalizedGender = gender == null ? "" : gender.trim();
        if (!normalizedGender.isEmpty() && !normalizedGender.equals("男") && !normalizedGender.equals("女")) {
            throw new IllegalArgumentException("性别只能是男、女或留空");
        }

        String normalizedNote = note == null ? "" : note.trim();
        if (normalizedNote.length() > 500) {
            throw new IllegalArgumentException("备注不能超过500个字");
        }

        if (memberRepository.findByPhone(trimmedPhone).isPresent()) {
            throw new IllegalArgumentException("该手机号已登记，请搜索已有会员");
        }

        Member member = new Member();
        member.setMemberNumber(CodeGenerator.next("M"));
        member.setName(trimmedName);
        member.setPhone(trimmedPhone);
        member.setGender(normalizedGender);
        member.setNote(normalizedNote);
        member.setActive(true);

        long id = memberRepository.insert(member);
        return getMember(id);
    }

    public Member getMember(long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("会员不存在"));
    }

    public List<Member> searchMembers(String keyword) {
        return memberRepository.search(keyword);
    }

    public Member toggleActive(long id) {
        Member member = getMember(id);
        int rows = memberRepository.updateActive(id, !Boolean.TRUE.equals(member.getActive()));
        if (rows != 1) {
            throw new IllegalStateException("更新会员状态失败");
        }
        return getMember(id);
    }
}