package com.chencheng.fitness;

import com.chencheng.fitness.support.Money;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void parsesYuanWithAtMostTwoDecimalsAndFormatsCents() {
        assertThat(Money.parseYuanToCents("199.00")).isEqualTo(19900);
        assertThat(Money.parseYuanToCents(" 0.1 ")).isEqualTo(10);
        assertThat(Money.parseYuanToCents("0")).isZero();
        assertThat(Money.formatCents(19900)).isEqualTo("199.00");
        assertThat(Money.formatCents(5L)).isEqualTo("0.05");
    }

    @Test
    void rejectsInvalidAmountInput() {
        assertThatThrownBy(() -> Money.parseYuanToCents(""))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("金额不能为空");
        assertThatThrownBy(() -> Money.parseYuanToCents("199.005"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("金额最多保留两位小数");
        assertThatThrownBy(() -> Money.parseYuanToCents("-1"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("金额不能为负数");
        assertThatThrownBy(() -> Money.parseYuanToCents("abc"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("金额格式不正确");
        assertThatThrownBy(() -> Money.parseYuanToCents("99999999999"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("金额过大");
    }
}