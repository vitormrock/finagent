package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.Optional;

/**
 * Porta de persistência do domínio para consulta e mutação de orçamentos, entradas e despesas.
 */
public interface BudgetRepository {

    record PersistedExpense(YearMonth yearMonth, ExpenseEntry expense) {
    }

    record PersistedIncome(YearMonth yearMonth, IncomeEntry income) {
    }

    Optional<MonthlyBudget> findByYearMonth(YearMonth yearMonth);

    Optional<PersistedExpense> findExpenseById(String id);

    Optional<PersistedIncome> findIncomeById(String id);

    ExpenseEntry createExpense(YearMonth yearMonth, ExpenseEntry expense);

    ExpenseEntry updateExpense(ExpenseEntry expense);

    IncomeEntry updateIncome(IncomeEntry income);
}
