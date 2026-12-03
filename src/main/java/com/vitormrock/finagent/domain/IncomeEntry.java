package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa uma entrada financeira mensal (salário, extra ou Vale Alimentação),
 * associada a um morador específico (memberId) ou à opção "Da Casa" (memberId == null).
 */
public record IncomeEntry(
        String id,
        String description,
        BigDecimal amount,
        BigDecimal originalAmount,
        Integer receiptDay,
        IncomeType type,
        PersonOwner owner,
        String memberId,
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
        if (receiptDay != null && (receiptDay < 1 || receiptDay > 31)) {
            throw new IllegalArgumentException("O dia de recebimento deve estar entre 1 e 31");
        }
        if (memberId != null) {
            String trimmed = memberId.trim();
            memberId = (trimmed.isEmpty() || FamilyAccount.HOUSE_SHARED_KEY.equalsIgnoreCase(trimmed))
                    ? null
                    : trimmed;
        }
        note = note == null ? "" : note;
    }

    public IncomeEntry(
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
        this(id, description, amount, originalAmount, receiptDay, type, owner, null, received, note);
    }
}
