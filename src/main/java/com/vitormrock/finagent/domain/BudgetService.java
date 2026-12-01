package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.Objects;

/**
 * Serviço de aplicação do domínio para consulta do orçamento mensal e seus cálculos.
 */
@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final BudgetCalculatorService budgetCalculatorService;

    public BudgetService(BudgetRepository budgetRepository, BudgetCalculatorService budgetCalculatorService) {
        this.budgetRepository = Objects.requireNonNull(budgetRepository);
        this.budgetCalculatorService = Objects.requireNonNull(budgetCalculatorService);
    }

    public BudgetOverview getBudgetOverview(YearMonth yearMonth) {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        MonthlyBudget budget = budgetRepository.findByYearMonth(yearMonth)
                .orElseThrow(() -> new BudgetNotFoundException(yearMonth));

        BudgetCalculationReport report = budgetCalculatorService.calculate(budget);
        return new BudgetOverview(budget, report);
    }
}
