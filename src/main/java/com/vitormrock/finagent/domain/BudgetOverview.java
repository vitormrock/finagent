package com.vitormrock.finagent.domain;

import java.util.Objects;

/**
 * Visão consolidada do orçamento de um mês com dados brutos e relatório calculado.
 */
public record BudgetOverview(
        MonthlyBudget budget,
        BudgetCalculationReport report
) {
    public BudgetOverview {
        Objects.requireNonNull(budget, "MonthlyBudget must not be null");
        Objects.requireNonNull(report, "BudgetCalculationReport must not be null");
    }
}
