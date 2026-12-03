package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.BudgetRepository;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.MonthlyBudget;
import com.vitormrock.finagent.domain.ResourceNotFoundException;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador Spring Data JPA da porta BudgetRepository, garantindo isolamento multi-família
 * por userId em todas as leituras e gravações.
 */
@Repository
public class JpaBudgetRepositoryAdapter implements BudgetRepository {

    private final SpringDataFamilyUserRepository userJpaRepository;
    private final SpringDataMonthlyBudgetRepository budgetJpaRepository;
    private final SpringDataIncomeRepository incomeJpaRepository;
    private final SpringDataExpenseRepository expenseJpaRepository;

    public JpaBudgetRepositoryAdapter(
            SpringDataFamilyUserRepository userJpaRepository,
            SpringDataMonthlyBudgetRepository budgetJpaRepository,
            SpringDataIncomeRepository incomeJpaRepository,
            SpringDataExpenseRepository expenseJpaRepository
    ) {
        this.userJpaRepository = userJpaRepository;
        this.budgetJpaRepository = budgetJpaRepository;
        this.incomeJpaRepository = incomeJpaRepository;
        this.expenseJpaRepository = expenseJpaRepository;
    }

    @Override
    public Optional<MonthlyBudget> findByUserAndYearMonth(String userId, YearMonth yearMonth) {
        return budgetJpaRepository.findByUserIdAndYearMonth(userId, yearMonth.toString())
                .map(this::toDomainMonthlyBudget);
    }

    @Override
    public List<MonthlyBudget> findAllByUser(String userId) {
        return budgetJpaRepository.findByUserIdOrderByYearMonthAsc(userId)
                .stream()
                .map(this::toDomainMonthlyBudget)
                .toList();
    }

    @Override
    public Optional<PersistedExpense> findExpenseByIdAndUser(String id, String userId) {
        return expenseJpaRepository.findWithBudgetByIdAndUserId(id, userId)
                .map(entity -> new PersistedExpense(
                        YearMonth.parse(entity.getBudget().getYearMonth()),
                        entity.toDomain()
                ));
    }

    @Override
    public Optional<PersistedIncome> findIncomeByIdAndUser(String id, String userId) {
        return incomeJpaRepository.findWithBudgetByIdAndUserId(id, userId)
                .map(entity -> new PersistedIncome(
                        YearMonth.parse(entity.getBudget().getYearMonth()),
                        entity.toDomain()
                ));
    }

    @Override
    public ExpenseEntry createExpense(String userId, YearMonth yearMonth, ExpenseEntry expense) {
        MonthlyBudgetJpaEntity budgetEntity = getOrCreateBudgetEntity(userId, yearMonth);
        int nextSortOrder = expenseJpaRepository.findMaxSortOrderByBudgetId(budgetEntity.getId()) + 1;

        ExpenseJpaEntity entity = new ExpenseJpaEntity(
                expense.id(),
                budgetEntity,
                expense.description(),
                expense.amount(),
                expense.category(),
                expense.scope(),
                expense.memberId(),
                expense.dueDay(),
                expense.recurring(),
                expense.paid(),
                expense.active(),
                expense.excludeInProjection(),
                expense.note(),
                nextSortOrder
        );

        return expenseJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public IncomeEntry createIncome(String userId, YearMonth yearMonth, IncomeEntry income) {
        MonthlyBudgetJpaEntity budgetEntity = getOrCreateBudgetEntity(userId, yearMonth);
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
                income.memberId(),
                income.received(),
                income.note(),
                nextSortOrder
        );

        return incomeJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public ExpenseEntry updateExpense(String userId, ExpenseEntry expense) {
        ExpenseJpaEntity entity = expenseJpaRepository.findWithBudgetByIdAndUserId(expense.id(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", expense.id()));

        entity.applyUpdate(expense);
        return expenseJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public IncomeEntry updateIncome(String userId, IncomeEntry income) {
        IncomeJpaEntity entity = incomeJpaRepository.findWithBudgetByIdAndUserId(income.id(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", income.id()));

        entity.applyUpdate(income);
        return incomeJpaRepository.saveAndFlush(entity).toDomain();
    }

    @Override
    public PersistedExpense deleteExpense(String userId, String id) {
        ExpenseJpaEntity entity = expenseJpaRepository.findWithBudgetByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", id));
        PersistedExpense snapshot = new PersistedExpense(
                YearMonth.parse(entity.getBudget().getYearMonth()),
                entity.toDomain()
        );
        expenseJpaRepository.delete(entity);
        expenseJpaRepository.flush();
        return snapshot;
    }

    @Override
    public PersistedIncome deleteIncome(String userId, String id) {
        IncomeJpaEntity entity = incomeJpaRepository.findWithBudgetByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", id));
        PersistedIncome snapshot = new PersistedIncome(
                YearMonth.parse(entity.getBudget().getYearMonth()),
                entity.toDomain()
        );
        incomeJpaRepository.delete(entity);
        incomeJpaRepository.flush();
        return snapshot;
    }

    private MonthlyBudget toDomainMonthlyBudget(MonthlyBudgetJpaEntity budgetEntity) {
        List<IncomeEntry> incomes = incomeJpaRepository
                .findByBudgetIdOrderBySortOrderAscIdAsc(budgetEntity.getId())
                .stream()
                .map(IncomeJpaEntity::toDomain)
                .toList();

        List<ExpenseEntry> expenses = expenseJpaRepository
                .findByBudgetIdOrderedByDueDay(budgetEntity.getId())
                .stream()
                .map(ExpenseJpaEntity::toDomain)
                .toList();

        return new MonthlyBudget(YearMonth.parse(budgetEntity.getYearMonth()), incomes, expenses);
    }

    private MonthlyBudgetJpaEntity getOrCreateBudgetEntity(String userId, YearMonth yearMonth) {
        return budgetJpaRepository.findByUserIdAndYearMonth(userId, yearMonth.toString())
                .orElseGet(() -> {
                    FamilyUserJpaEntity userEntity = userJpaRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", userId));
                    MonthlyBudgetJpaEntity created = new MonthlyBudgetJpaEntity(
                            "bgt-" + UUID.randomUUID(),
                            userEntity,
                            yearMonth.toString()
                    );
                    return budgetJpaRepository.saveAndFlush(created);
                });
    }
}
