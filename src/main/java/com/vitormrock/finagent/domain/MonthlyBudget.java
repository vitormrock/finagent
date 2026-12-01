package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Agregado de orçamento mensal contendo entradas e despesas de um período (ex: 2026-11).
 */
public record MonthlyBudget(
        YearMonth yearMonth,
        List<IncomeEntry> incomes,
        List<ExpenseEntry> expenses
) {

    public MonthlyBudget {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(incomes, "Incomes list must not be null");
        Objects.requireNonNull(expenses, "Expenses list must not be null");

        incomes = List.copyOf(incomes);
        expenses = List.copyOf(expenses);
    }
}
