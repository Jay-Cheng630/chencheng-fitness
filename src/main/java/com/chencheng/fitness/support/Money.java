package com.chencheng.fitness.support;

import java.math.BigDecimal;

/**
 * 金额输入用 BigDecimal 解析成整数分，避免直接用浮点数处理金额。
 */
public final class Money {

    private Money() {
    }

    /**
     * 把页面输入的元转换成整数分，例如 "199.00" -> 19900。
     */
    public static int parseYuanToCents(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("金额不能为空");
        }
        try {
            BigDecimal value = new BigDecimal(text.trim()).stripTrailingZeros();
            if (value.scale() > 2) {
                throw new IllegalArgumentException("金额最多保留两位小数");
            }
            if (value.signum() < 0) {
                throw new IllegalArgumentException("金额不能为负数");
            }
            BigDecimal cents = value.movePointRight(2);
            if (cents.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
                throw new IllegalArgumentException("金额过大");
            }
            return cents.intValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("金额格式不正确");
        }
    }

    /**
     * 把整数分格式化成两位小数的元，例如 19900 -> "199.00"。
     */
    public static String formatCents(int cents) {
        return formatCents((long) cents);
    }

    /**
     * 金额合计可能超过 int，提供 long 版本，同样用 BigDecimal 格式化。
     */
    public static String formatCents(long cents) {
        return BigDecimal.valueOf(cents, 2).toPlainString();
    }
}