package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa uma despesa mensal (fixa, variável ou parcelamento).
 */
public record ExpenseEntry(
        String id,
        String description,
        BigDecimal amount,
        ExpenseCategory category,
        ExpenseScope scope,
        boolean paid,
        boolean active,
        boolean excludeInProjection,
        String note
) {

    public ExpenseEntry {
        Objects.requireNonNull(id, "Expense id must not be null");
        Objects.requireNonNull(description, "Expense description must not be null");
        Objects.requireNonNull(amount, "Expense amount must not be null");
        Objects.requireNonNull(category, "Expense category must not be null");
        Objects.requireNonNull(scope, "Expense scope must not be null");

        amount = Money.scale(amount);
        if (amount.compareTo(Money.ZERO) < 0) {
            throw new IllegalArgumentException("Expense amount must not be negative");
        }
        note = note == null ? "" : note;
    }
}
