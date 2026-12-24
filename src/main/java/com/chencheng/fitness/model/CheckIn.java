package com.chencheng.fitness.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class CheckIn {

    private Long id;
    private Long cardId;
    private Long memberId;
    private LocalDateTime checkInTime;
    private LocalDate checkInDate;
    private String dayKey;
    private Integer remainingUsesAfter;
    private String requestToken;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCardId() {
        return cardId;
    }

    public void setCardId(Long cardId) {
        this.cardId = cardId;
    }

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public LocalDateTime getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(LocalDateTime checkInTime) {
        this.checkInTime = checkInTime;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public String getDayKey() {
        return dayKey;
    }

    public void setDayKey(String dayKey) {
        this.dayKey = dayKey;
    }

    public Integer getRemainingUsesAfter() {
        return remainingUsesAfter;
    }

    public void setRemainingUsesAfter(Integer remainingUsesAfter) {
        this.remainingUsesAfter = remainingUsesAfter;
    }

    public String getRequestToken() {
        return requestToken;
    }

    public void setRequestToken(String requestToken) {
        this.requestToken = requestToken;
    }
}