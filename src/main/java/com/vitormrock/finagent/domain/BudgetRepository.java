package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Porta de persistência para consulta e armazenamento de orçamentos mensais.
 */
public interface BudgetRepository {

    Optional<MonthlyBudget> findByYearMonth(YearMonth yearMonth);
}
