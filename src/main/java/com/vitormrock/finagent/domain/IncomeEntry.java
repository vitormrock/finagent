package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa uma entrada financeira mensal (salário, extra ou Vale Alimentação).
 */
public record IncomeEntry(
        String id,
        String description,
        BigDecimal amount,
        BigDecimal originalAmount,
        Integer receiptDay,
        IncomeType type,
        PersonOwner owner,
        boolean received,
        String note
) {

    public IncomeEntry {
        Objects.requireNonNull(id, "Income id must not be null");
        Objects.requireNonNull(description, "Income description must not be null");
        Objects.requireNonNull(amount, "Income amount must not be null");
        Objects.requireNonNull(type, "Income type must not be null");
        Objects.requireNonNull(owner, "Income owner must not be null");

        amount = Money.scale(amount);
        if (amount.compareTo(Money.ZERO) < 0) {
            throw new IllegalArgumentException("Income amount must not be negative");
        }
        if (originalAmount != null) {
            originalAmount = Money.scale(originalAmount);
        }
        note = note == null ? "" : note;
    }
}
