package com.chencheng.fitness.model;

import com.chencheng.fitness.support.BusinessTime;
import com.chencheng.fitness.support.Money;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class MemberCard {

    private Long id;
    private String cardNumber;
    private Long memberId;
    private Long cardTypeId;
    private String cardTypeName;
    private String cardKind;
    private Integer priceCents;
    private Integer validDays;
    private Integer totalUses;
    private Integer remainingUses;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private LocalDateTime createdAt;
    private String memberName;
    private String memberNumber;
    private String memberPhone;
    private Integer expiringCardCount;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCardNumber() {
        return cardNumber;
    }

    public void setCardNumber(String cardNumber) {
        this.cardNumber = cardNumber;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public Long getCardTypeId() {
        return cardTypeId;
    }

    public void setCardTypeId(Long cardTypeId) {
        this.cardTypeId = cardTypeId;
    }

    public String getCardTypeName() {
        return cardTypeName;
    }

    public void setCardTypeName(String cardTypeName) {
        this.cardTypeName = cardTypeName;
    }

    public String getCardKind() {
        return cardKind;
    }

    public void setCardKind(String cardKind) {
        this.cardKind = cardKind;
    }

    public Integer getPriceCents() {
        return priceCents;
    }

    public String getPriceYuan() {
        return priceCents == null ? "" : Money.formatCents(priceCents);
    }

    public void setPriceCents(Integer priceCents) {
        this.priceCents = priceCents;
    }

    public Integer getValidDays() {
        return validDays;
    }

    public void setValidDays(Integer validDays) {
        this.validDays = validDays;
    }

    public Integer getTotalUses() {
        return totalUses;
    }

    public void setTotalUses(Integer totalUses) {
        this.totalUses = totalUses;
    }

    public Integer getRemainingUses() {
        return remainingUses;
    }

    public void setRemainingUses(Integer remainingUses) {
        this.remainingUses = remainingUses;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public String getStatus() {
        return status;
    }

    /**
     * 页面展示用状态：数据库里的正常卡还要结合日期显示“未生效”或“已过期”。
     */
    public String getDisplayStatus() {
        if (!"正常".equals(status)) {
            return status == null ? "" : status;
        }
        LocalDate today = BusinessTime.today();
        if (startDate != null && today.isBefore(startDate)) {
            return "未生效";
        }
        if (endDate != null && today.isAfter(endDate)) {
            return "已过期";
        }
        return "正常";
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }

    public String getMemberNumber() {
        return memberNumber;
    }

    public void setMemberNumber(String memberNumber) {
        this.memberNumber = memberNumber;
    }

    public String getMemberPhone() {
        return memberPhone;
    }

    public void setMemberPhone(String memberPhone) {
        this.memberPhone = memberPhone;
    }

    public Integer getExpiringCardCount() {
        return expiringCardCount;
    }

    public void setExpiringCardCount(Integer expiringCardCount) {
        this.expiringCardCount = expiringCardCount;
    }
}