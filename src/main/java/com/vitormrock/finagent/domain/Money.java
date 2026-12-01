package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Utilitário centralizado para operações monetárias com escala 2 e arredondamento HALF_UP.
 * Proibido o uso de double ou float em qualquer cálculo financeiro do domínio.
 */
public final class Money {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    public static final BigDecimal ZERO = new BigDecimal("0.00");
    public static final BigDecimal TWO = new BigDecimal("2.00");
    public static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private Money() {
    }

    public static BigDecimal of(String value) {
        Objects.requireNonNull(value, "Monetary string value must not be null");
        return scale(new BigDecimal(value));
    }

    public static BigDecimal scale(BigDecimal value) {
        Objects.requireNonNull(value, "Monetary value must not be null");
        return value.setScale(SCALE, ROUNDING);
    }

    public static BigDecimal divideByTwo(BigDecimal value) {
        return scale(value).divide(TWO, SCALE, ROUNDING);
    }

    public static BigDecimal percentage(BigDecimal part, BigDecimal total) {
        BigDecimal scaledTotal = scale(total);
        if (scaledTotal.compareTo(ZERO) <= 0) {
            return ZERO;
        }
        return scale(part).multiply(HUNDRED).divide(scaledTotal, SCALE, ROUNDING);
    }
}
