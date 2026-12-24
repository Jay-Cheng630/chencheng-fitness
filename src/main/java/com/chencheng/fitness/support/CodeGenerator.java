package com.chencheng.fitness.support;

import java.util.UUID;

/**
 * 生成会员号、卡号、交易号和防重复提交令牌。
 */
public final class CodeGenerator {

    private CodeGenerator() {
    }

    public static String next(String prefix) {
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        return prefix + random;
    }

    public static String requestToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}