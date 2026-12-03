package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Resultado consolidado do cálculo de um cenário de orçamento mensal (atual ou projetado),
 * incluindo o modo de divisão e o resumo individual dinâmico de cada morador.
 */
public record BudgetScenarioResult(
        SplitMode splitMode,
        BigDecimal cashIncome,
        BigDecimal foodVoucherIncome,
        BigDecimal totalIncome,
        BigDecimal totalExpenses,
        BigDecimal cashExpenses,
        BigDecimal freeBalance,
        BigDecimal freeCashBalance,
        BigDecimal splitEach,
        BigDecimal userShare,
        BigDecimal motherShare,
        BigDecimal commitmentPercentage,
        FoodVoucherAllocation foodVoucher,
        Map<ExpenseGroup, BigDecimal> subtotalsByGroup,
        List<MemberShareSummary> memberShares
) {
    public BudgetScenarioResult {
        splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;
        Objects.requireNonNull(foodVoucher, "FoodVoucherAllocation must not be null");
        Objects.requireNonNull(subtotalsByGroup, "Subtotals map must not be null");

        cashIncome = Money.scale(cashIncome);
        foodVoucherIncome = Money.scale(foodVoucherIncome);
        totalIncome = Money.scale(totalIncome);
        totalExpenses = Money.scale(totalExpenses);
        cashExpenses = Money.scale(cashExpenses);
        freeBalance = Money.scale(freeBalance);
        freeCashBalance = Money.scale(freeCashBalance);
        splitEach = Money.scale(splitEach);
        userShare = Money.scale(userShare);
        motherShare = Money.scale(motherShare);
        commitmentPercentage = Money.scale(commitmentPercentage);

        Map<ExpenseGroup, BigDecimal> normalizedMap = new EnumMap<>(ExpenseGroup.class);
        subtotalsByGroup.forEach((group, val) -> normalizedMap.put(group, Money.scale(val)));
        subtotalsByGroup = Collections.unmodifiableMap(normalizedMap);
        memberShares = memberShares != null ? List.copyOf(memberShares) : List.of();
    }
}
