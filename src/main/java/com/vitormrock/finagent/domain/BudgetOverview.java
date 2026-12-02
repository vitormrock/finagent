package com.vitormrock.finagent.domain;

import java.util.Objects;

/**
 * Visão consolidada do orçamento de um mês para uma família específica, incluindo estado de Undo/Redo.
 */
public record BudgetOverview(
        String displayName,
        String partnerName,
        MonthlyBudget budget,
        BudgetCalculationReport report,
        HistoryState history
) {
    public BudgetOverview {
        displayName = (displayName == null || displayName.isBlank()) ? "Você" : displayName;
        partnerName = (partnerName == null || partnerName.isBlank()) ? "Mãe" : partnerName;
        Objects.requireNonNull(budget, "MonthlyBudget must not be null");
        Objects.requireNonNull(report, "BudgetCalculationReport must not be null");
        history = history != null ? history : HistoryState.EMPTY;
    }
}
