package com.vitormrock.finagent.domain;

import java.util.List;
import java.util.Objects;

/**
 * Visão consolidada do orçamento de um mês para uma família específica, incluindo
 * lista dinâmica de moradores, modo de divisão e estado de Undo/Redo.
 */
public record BudgetOverview(
        String displayName,
        String partnerName,
        SplitMode splitMode,
        List<FamilyMember> members,
        MonthlyBudget budget,
        BudgetCalculationReport report,
        HistoryState history
) {
    public BudgetOverview {
        displayName = (displayName == null || displayName.isBlank()) ? "Você" : displayName;
        partnerName = partnerName == null ? "" : partnerName;
        splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;
        members = members != null ? List.copyOf(members) : List.of();
        Objects.requireNonNull(budget, "MonthlyBudget must not be null");
        Objects.requireNonNull(report, "BudgetCalculationReport must not be null");
        history = history != null ? history : HistoryState.EMPTY;
    }
}
