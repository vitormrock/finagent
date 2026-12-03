package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Porta de persistência do domínio com isolamento estrito por usuário/família (userId).
 */
public interface BudgetRepository {

    record PersistedExpense(YearMonth yearMonth, ExpenseEntry expense) {
    }

    record PersistedIncome(YearMonth yearMonth, IncomeEntry income) {
    }

    Optional<MonthlyBudget> findByUserAndYearMonth(String userId, YearMonth yearMonth);

    default List<MonthlyBudget> findAllByUser(String userId) {
        return List.of();
    }

    Optional<PersistedExpense> findExpenseByIdAndUser(String id, String userId);

    Optional<PersistedIncome> findIncomeByIdAndUser(String id, String userId);

    ExpenseEntry createExpense(String userId, YearMonth yearMonth, ExpenseEntry expense);

    IncomeEntry createIncome(String userId, YearMonth yearMonth, IncomeEntry income);

    ExpenseEntry updateExpense(String userId, ExpenseEntry expense);

    IncomeEntry updateIncome(String userId, IncomeEntry income);

    PersistedExpense deleteExpense(String userId, String id);

    PersistedIncome deleteIncome(String userId, String id);
}
