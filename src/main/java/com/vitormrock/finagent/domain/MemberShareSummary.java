package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Resumo financeiro individual de um morador conforme o modo de divisão ativo da família.
 */
public record MemberShareSummary(
        String memberId,
        String memberName,
        BigDecimal sharePercentage,
        BigDecimal ownIncome,
        BigDecimal houseExpenseShare,
        BigDecimal personalExpenses,
        BigDecimal remainingBalance
) {
    public MemberShareSummary {
        Objects.requireNonNull(memberId, "MemberId must not be null");
        Objects.requireNonNull(memberName, "MemberName must not be null");
        sharePercentage = Money.scale(sharePercentage);
        ownIncome = Money.scale(ownIncome);
        houseExpenseShare = Money.scale(houseExpenseShare);
        personalExpenses = Money.scale(personalExpenses);
        remainingBalance = Money.scale(remainingBalance);
    }
}
