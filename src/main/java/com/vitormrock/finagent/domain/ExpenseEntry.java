package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa uma despesa mensal (fixa, variável ou parcelamento), associada a um morador
 * específico (memberId) ou à opção "Da Casa" (memberId == null), com dia opcional de vencimento.
 */
public record ExpenseEntry(
        String id,
        String description,
        BigDecimal amount,
        ExpenseCategory category,
        ExpenseScope scope,
        String memberId,
        Integer dueDay,
        boolean recurring,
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
        if (dueDay != null && (dueDay < 1 || dueDay > 31)) {
            throw new IllegalArgumentException("O dia de vencimento deve estar entre 1 e 31");
        }
        if (memberId != null) {
            String trimmed = memberId.trim();
            memberId = (trimmed.isEmpty() || FamilyAccount.HOUSE_SHARED_KEY.equalsIgnoreCase(trimmed))
                    ? null
                    : trimmed;
        }
        note = note == null ? "" : note;
    }

    public ExpenseEntry(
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
        this(
                id,
                description,
                amount,
                category,
                scope,
                null,
                null,
                !excludeInProjection,
                paid,
                active,
                excludeInProjection,
                note
        );
    }
}
