package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * Serviço de domínio para consulta e mutação transacional do orçamento mensal,
 * garantindo recálculo imediato de todos os indicadores após cada alteração.
 */
@Service
public class BudgetService {

    public record ExpenseMutationResult(ExpenseEntry expense, BudgetOverview overview) {
    }

    public record IncomeMutationResult(IncomeEntry income, BudgetOverview overview) {
    }

    private final BudgetRepository budgetRepository;
    private final BudgetCalculatorService budgetCalculatorService;

    public BudgetService(BudgetRepository budgetRepository, BudgetCalculatorService budgetCalculatorService) {
        this.budgetRepository = Objects.requireNonNull(budgetRepository);
        this.budgetCalculatorService = Objects.requireNonNull(budgetCalculatorService);
    }

    @Transactional(readOnly = true)
    public BudgetOverview getBudgetOverview(YearMonth yearMonth) {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        MonthlyBudget budget = budgetRepository.findByYearMonth(yearMonth)
                .orElseThrow(() -> new BudgetNotFoundException(yearMonth));

        BudgetCalculationReport report = budgetCalculatorService.calculate(budget);
        return new BudgetOverview(budget, report);
    }

    @Transactional
    public ExpenseMutationResult updateExpense(
            String id,
            BigDecimal amount,
            Boolean paid,
            String description,
            String note,
            Boolean excludeInProjection
    ) {
        Objects.requireNonNull(id, "Expense id must not be null");

        BudgetRepository.PersistedExpense currentRecord = budgetRepository.findExpenseById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", id));

        ExpenseEntry current = currentRecord.expense();

        String updatedDescription = current.description();
        if (description != null) {
            String trimmed = description.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("A descrição da despesa não pode ser vazia");
            }
            updatedDescription = trimmed;
        }

        BigDecimal updatedAmount = amount != null ? Money.scale(amount) : current.amount();
        boolean updatedPaid = paid != null ? paid : current.paid();
        String updatedNote = note != null ? note.trim() : current.note();
        boolean updatedExclude = excludeInProjection != null ? excludeInProjection : current.excludeInProjection();

        ExpenseEntry updatedExpense = new ExpenseEntry(
                current.id(),
                updatedDescription,
                updatedAmount,
                current.category(),
                current.scope(),
                updatedPaid,
                current.active(),
                updatedExclude,
                updatedNote
        );

        ExpenseEntry saved = budgetRepository.updateExpense(updatedExpense);
        BudgetOverview recalculated = getBudgetOverview(currentRecord.yearMonth());
        return new ExpenseMutationResult(saved, recalculated);
    }

    @Transactional
    public IncomeMutationResult updateIncome(
            String id,
            BigDecimal amount,
            Boolean received,
            String description,
            String note
    ) {
        Objects.requireNonNull(id, "Income id must not be null");

        BudgetRepository.PersistedIncome currentRecord = budgetRepository.findIncomeById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", id));

        IncomeEntry current = currentRecord.income();

        String updatedDescription = current.description();
        if (description != null) {
            String trimmed = description.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("A descrição da entrada não pode ser vazia");
            }
            updatedDescription = trimmed;
        }

        BigDecimal updatedAmount = amount != null ? Money.scale(amount) : current.amount();
        boolean updatedReceived = received != null ? received : current.received();
        String updatedNote = note != null ? note.trim() : current.note();

        IncomeEntry updatedIncome = new IncomeEntry(
                current.id(),
                updatedDescription,
                updatedAmount,
                current.originalAmount(),
                current.receiptDay(),
                current.type(),
                current.owner(),
                updatedReceived,
                updatedNote
        );

        IncomeEntry saved = budgetRepository.updateIncome(updatedIncome);
        BudgetOverview recalculated = getBudgetOverview(currentRecord.yearMonth());
        return new IncomeMutationResult(saved, recalculated);
    }

    @Transactional
    public ExpenseMutationResult createExpense(
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseScope scope,
            boolean paid,
            boolean excludeInProjection,
            String note
    ) {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(description, "Description must not be null");
        String trimmedDescription = description.trim();
        if (trimmedDescription.isEmpty()) {
            throw new IllegalArgumentException("A descrição da despesa não pode ser vazia");
        }

        ExpenseEntry newExpense = new ExpenseEntry(
                "exp-" + UUID.randomUUID(),
                trimmedDescription,
                Money.scale(amount),
                category,
                scope,
                paid,
                true,
                excludeInProjection,
                note == null ? "" : note.trim()
        );

        ExpenseEntry saved = budgetRepository.createExpense(yearMonth, newExpense);
        BudgetOverview recalculated = getBudgetOverview(yearMonth);
        return new ExpenseMutationResult(saved, recalculated);
    }

    @Transactional
    public IncomeMutationResult createIncome(
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            IncomeType type,
            PersonOwner owner,
            boolean received,
            String note
    ) {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(description, "Description must not be null");
        String trimmedDescription = description.trim();
        if (trimmedDescription.isEmpty()) {
            throw new IllegalArgumentException("A descrição da entrada não pode ser vazia");
        }

        IncomeEntry newIncome = new IncomeEntry(
                "inc-" + UUID.randomUUID(),
                trimmedDescription,
                Money.scale(amount),
                null,
                null,
                type != null ? type : IncomeType.CASH,
                owner != null ? owner : PersonOwner.USER,
                received,
                note == null ? "" : note.trim()
        );

        IncomeEntry saved = budgetRepository.createIncome(yearMonth, newIncome);
        BudgetOverview recalculated = getBudgetOverview(yearMonth);
        return new IncomeMutationResult(saved, recalculated);
    }

    @Transactional
    public BudgetOverview deleteExpense(String id) {
        YearMonth period = budgetRepository.deleteExpense(id);
        return getBudgetOverview(period);
    }

    @Transactional
    public BudgetOverview deleteIncome(String id) {
        YearMonth period = budgetRepository.deleteIncome(id);
        return getBudgetOverview(period);
    }
}
