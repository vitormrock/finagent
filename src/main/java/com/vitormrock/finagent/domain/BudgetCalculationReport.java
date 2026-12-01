package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.Objects;

/**
 * Relatório completo contendo o cálculo do mês atual e a projeção sem parcelas específicas.
 */
public record BudgetCalculationReport(
        YearMonth yearMonth,
        BudgetScenarioResult current,
        ProjectionSummary projection
) {
    public BudgetCalculationReport {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(current, "Current scenario result must not be null");
        Objects.requireNonNull(projection, "Projection summary must not be null");
    }
}
