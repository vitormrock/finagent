package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.BudgetNotFoundException;
import com.vitormrock.finagent.domain.BudgetRepository;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.MonthlyBudget;
import com.vitormrock.finagent.domain.ResourceNotFoundException;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * Adaptador Spring Data JPA da porta BudgetRepository, isolando entidades JPA do domínio puro.
 */
@Repository
public class JpaBudgetRepositoryAdapter implements BudgetRepository {

    private final SpringDataMonthlyBudgetRepository budgetJpaRepository;
    private final SpringDataIncomeRepository incomeJpaRepository;
    private final SpringDataExpenseRepository expenseJpaRepository;

    public JpaBudgetRepositoryAdapter(
            SpringDataMonthlyBudgetRepository budgetJpaRepository,
            SpringDataIncomeRepository incomeJpaRepository,
            SpringDataExpenseRepository expenseJpaRepository
    ) {
        this.budgetJpaRepository = budgetJpaRepository;
        this.incomeJpaRepository = incomeJpaRepository;
        this.expenseJpaRepository = expenseJpaRepository;
    }

    @Override
    public Optional<MonthlyBudget> findByYearMonth(YearMonth yearMonth) {
        return budgetJpaRepository.findByYearMonth(yearMonth.toString())
                .map(budgetEntity -> {
                    List<IncomeEntry> incomes = incomeJpaRepository
                            .findByBudgetIdOrderBySortOrderAscIdAsc(budgetEntity.getId())
                            .stream()
                            .map(IncomeJpaEntity::toDomain)
                            .toList();

                    List<ExpenseEntry> expenses = expenseJpaRepository
                            .findByBudgetIdOrderBySortOrderAscIdAsc(budgetEntity.getId())
                            .stream()
                            .map(ExpenseJpaEntity::toDomain)
                            .toList();

                    return new MonthlyBudget(yearMonth, incomes, expenses);
                });
    }

    @Override
    public Optional<PersistedExpense> findExpenseById(String id) {
        return expenseJpaRepository.findWithBudgetById(id)
                .map(entity -> new PersistedExpense(
                        YearMonth.parse(entity.getBudget().getYearMonth()),
                        entity.toDomain()
                ));
    }

    @Override
    public Optional<PersistedIncome> findIncomeById(String id) {
        return incomeJpaRepository.findWithBudgetById(id)
                .map(entity -> new PersistedIncome(
                        YearMonth.parse(entity.getBudget().getYearMonth()),
                        entity.toDomain()
                ));
    }

    @Override
    public ExpenseEntry createExpense(YearMonth yearMonth, ExpenseEntry expense) {
        MonthlyBudgetJpaEntity budgetEntity = budgetJpaRepository.findByYearMonth(yearMonth.toString())
                .orElseThrow(() -> new BudgetNotFoundException(yearMonth));

        int nextSortOrder = expenseJpaRepository.findMaxSortOrderByBudgetId(budgetEntity.getId()) + 1;

        ExpenseJpaEntity entity = new ExpenseJpaEntity(
                expense.id(),
                budgetEntity,
                expense.description(),
                expense.amount(),
                expense.category(),
                expense.scope(),
                expense.paid(),
                expense.active(),
                expense.excludeInProjection(),
                expense.note(),
                nextSortOrder
        );

        return expenseJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public IncomeEntry createIncome(YearMonth yearMonth, IncomeEntry income) {
        MonthlyBudgetJpaEntity budgetEntity = budgetJpaRepository.findByYearMonth(yearMonth.toString())
                .orElseThrow(() -> new BudgetNotFoundException(yearMonth));

        int nextSortOrder = incomeJpaRepository.findMaxSortOrderByBudgetId(budgetEntity.getId()) + 1;

        IncomeJpaEntity entity = new IncomeJpaEntity(
                income.id(),
                budgetEntity,
                income.description(),
                income.amount(),
                income.originalAmount(),
                income.receiptDay(),
                income.type(),
                income.owner(),
                income.received(),
                income.note(),
                nextSortOrder
        );

        return incomeJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public ExpenseEntry updateExpense(ExpenseEntry expense) {
        ExpenseJpaEntity entity = expenseJpaRepository.findById(expense.id())
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", expense.id()));

        entity.applyUpdate(expense);
        return expenseJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public IncomeEntry updateIncome(IncomeEntry income) {
        IncomeJpaEntity entity = incomeJpaRepository.findById(income.id())
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", income.id()));

        entity.applyUpdate(income);
        return incomeJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public YearMonth deleteExpense(String id) {
        ExpenseJpaEntity entity = expenseJpaRepository.findWithBudgetById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", id));
        YearMonth period = YearMonth.parse(entity.getBudget().getYearMonth());
        expenseJpaRepository.delete(entity);
        expenseJpaRepository.flush();
        return period;
    }

    @Override
    public YearMonth deleteIncome(String id) {
        IncomeJpaEntity entity = incomeJpaRepository.findWithBudgetById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", id));
        YearMonth period = YearMonth.parse(entity.getBudget().getYearMonth());
        incomeJpaRepository.delete(entity);
        incomeJpaRepository.flush();
        return period;
    }
}
