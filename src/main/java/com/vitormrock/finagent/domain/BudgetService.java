package com.vitormrock.finagent.domain;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Serviço de domínio para consulta e mutação transacional isolada por família/usuário,
 * registrando cada alteração na Lista Duplamente Encadeada (Undo/Redo) e notificando
 * ouvintes de invalidação de cache da IA.
 */
@Service
public class BudgetService {

    public record ExpenseMutationResult(ExpenseEntry expense, BudgetOverview overview) {
    }

    public record IncomeMutationResult(IncomeEntry income, BudgetOverview overview) {
    }

    private final BudgetRepository budgetRepository;
    private final BudgetCalculatorService budgetCalculatorService;
    private final UserSessionHistoryService historyService;
    private final List<BudgetMutationListener> mutationListeners;

    @Autowired
    public BudgetService(
            BudgetRepository budgetRepository,
            BudgetCalculatorService budgetCalculatorService,
            UserSessionHistoryService historyService,
            List<BudgetMutationListener> mutationListeners
    ) {
        this.budgetRepository = Objects.requireNonNull(budgetRepository);
        this.budgetCalculatorService = Objects.requireNonNull(budgetCalculatorService);
        this.historyService = Objects.requireNonNull(historyService);
        this.mutationListeners = mutationListeners != null ? List.copyOf(mutationListeners) : List.of();
    }

    @Transactional(readOnly = true)
    public BudgetOverview getBudgetOverview(FamilyAccount account, YearMonth yearMonth) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");

        // Cada conta começa zerada: se ainda não houver registros no mês, retorna orçamento vazio (R$ 0,00)
        MonthlyBudget budget = budgetRepository.findByUserAndYearMonth(account.id(), yearMonth)
                .orElseGet(() -> new MonthlyBudget(yearMonth, List.of(), List.of()));

        BudgetCalculationReport report = budgetCalculatorService.calculate(budget);
        HistoryState historyState = historyService.getState(account.id());
        return new BudgetOverview(account.displayName(), account.partnerName(), budget, report, historyState);
    }

    @Transactional
    public ExpenseMutationResult updateExpense(
            FamilyAccount account,
            String id,
            BigDecimal amount,
            Boolean paid,
            String description,
            String note,
            Boolean excludeInProjection
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(id, "Expense id must not be null");

        BudgetRepository.PersistedExpense currentRecord = budgetRepository.findExpenseByIdAndUser(id, account.id())
                .orElseThrow(() -> new ResourceNotFoundException("Despesa", id));

        ExpenseEntry before = currentRecord.expense();

        String updatedDescription = before.description();
        if (description != null) {
            String trimmed = description.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("A descrição da conta não pode ser vazia");
            }
            updatedDescription = trimmed;
        }

        BigDecimal updatedAmount = amount != null ? Money.scale(amount) : before.amount();
        boolean updatedPaid = paid != null ? paid : before.paid();
        String updatedNote = note != null ? note.trim() : before.note();
        boolean updatedExclude = excludeInProjection != null ? excludeInProjection : before.excludeInProjection();

        ExpenseEntry updatedExpense = new ExpenseEntry(
                before.id(),
                updatedDescription,
                updatedAmount,
                before.category(),
                before.scope(),
                updatedPaid,
                before.active(),
                updatedExclude,
                updatedNote
        );

        ExpenseEntry saved = budgetRepository.updateExpense(account.id(), updatedExpense);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.ExpenseUpdated(currentRecord.yearMonth(), before, saved)
        );
        notifyMutationListeners(account.id());

        BudgetOverview recalculated = getBudgetOverview(account, currentRecord.yearMonth());
        return new ExpenseMutationResult(saved, recalculated);
    }

    @Transactional
    public IncomeMutationResult updateIncome(
            FamilyAccount account,
            String id,
            BigDecimal amount,
            Boolean received,
            String description,
            String note
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(id, "Income id must not be null");

        BudgetRepository.PersistedIncome currentRecord = budgetRepository.findIncomeByIdAndUser(id, account.id())
                .orElseThrow(() -> new ResourceNotFoundException("Entrada", id));

        IncomeEntry before = currentRecord.income();

        String updatedDescription = before.description();
        if (description != null) {
            String trimmed = description.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("A descrição da entrada não pode ser vazia");
            }
            updatedDescription = trimmed;
        }

        BigDecimal updatedAmount = amount != null ? Money.scale(amount) : before.amount();
        boolean updatedReceived = received != null ? received : before.received();
        String updatedNote = note != null ? note.trim() : before.note();

        IncomeEntry updatedIncome = new IncomeEntry(
                before.id(),
                updatedDescription,
                updatedAmount,
                before.originalAmount(),
                before.receiptDay(),
                before.type(),
                before.owner(),
                updatedReceived,
                updatedNote
        );

        IncomeEntry saved = budgetRepository.updateIncome(account.id(), updatedIncome);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.IncomeUpdated(currentRecord.yearMonth(), before, saved)
        );
        notifyMutationListeners(account.id());

        BudgetOverview recalculated = getBudgetOverview(account, currentRecord.yearMonth());
        return new IncomeMutationResult(saved, recalculated);
    }

    @Transactional
    public ExpenseMutationResult createExpense(
            FamilyAccount account,
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseScope scope,
            boolean paid,
            boolean excludeInProjection,
            String note
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(description, "Description must not be null");
        String trimmedDescription = description.trim();
        if (trimmedDescription.isEmpty()) {
            throw new IllegalArgumentException("A descrição da conta não pode ser vazia");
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

        ExpenseEntry saved = budgetRepository.createExpense(account.id(), yearMonth, newExpense);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.ExpenseCreated(yearMonth, saved)
        );
        notifyMutationListeners(account.id());

        BudgetOverview recalculated = getBudgetOverview(account, yearMonth);
        return new ExpenseMutationResult(saved, recalculated);
    }

    @Transactional
    public IncomeMutationResult createIncome(
            FamilyAccount account,
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            IncomeType type,
            PersonOwner owner,
            boolean received,
            String note
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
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

        IncomeEntry saved = budgetRepository.createIncome(account.id(), yearMonth, newIncome);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.IncomeCreated(yearMonth, saved)
        );
        notifyMutationListeners(account.id());

        BudgetOverview recalculated = getBudgetOverview(account, yearMonth);
        return new IncomeMutationResult(saved, recalculated);
    }

    @Transactional
    public BudgetOverview deleteExpense(FamilyAccount account, String id) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        BudgetRepository.PersistedExpense deleted = budgetRepository.deleteExpense(account.id(), id);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.ExpenseDeleted(deleted.yearMonth(), deleted.expense())
        );
        notifyMutationListeners(account.id());
        return getBudgetOverview(account, deleted.yearMonth());
    }

    @Transactional
    public BudgetOverview deleteIncome(FamilyAccount account, String id) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        BudgetRepository.PersistedIncome deleted = budgetRepository.deleteIncome(account.id(), id);
        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.IncomeDeleted(deleted.yearMonth(), deleted.income())
        );
        notifyMutationListeners(account.id());
        return getBudgetOverview(account, deleted.yearMonth());
    }

    @Transactional
    public BudgetOverview undoLastAction(FamilyAccount account, YearMonth fallbackPeriod) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        BudgetHistoryAction action = historyService.popUndo(account.id())
                .orElseThrow(() -> new IllegalArgumentException("Não há nenhuma alteração recente para desfazer."));

        switch (action) {
            case BudgetHistoryAction.ExpenseCreated created ->
                    budgetRepository.deleteExpense(account.id(), created.created().id());
            case BudgetHistoryAction.ExpenseUpdated updated ->
                    budgetRepository.updateExpense(account.id(), updated.before());
            case BudgetHistoryAction.ExpenseDeleted deleted ->
                    budgetRepository.createExpense(account.id(), deleted.yearMonth(), deleted.deleted());
            case BudgetHistoryAction.IncomeCreated created ->
                    budgetRepository.deleteIncome(account.id(), created.created().id());
            case BudgetHistoryAction.IncomeUpdated updated ->
                    budgetRepository.updateIncome(account.id(), updated.before());
            case BudgetHistoryAction.IncomeDeleted deleted ->
                    budgetRepository.createIncome(account.id(), deleted.yearMonth(), deleted.deleted());
        }

        notifyMutationListeners(account.id());
        YearMonth period = action.yearMonth() != null ? action.yearMonth() : fallbackPeriod;
        return getBudgetOverview(account, period != null ? period : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD);
    }

    @Transactional
    public BudgetOverview redoLastAction(FamilyAccount account, YearMonth fallbackPeriod) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        BudgetHistoryAction action = historyService.popRedo(account.id())
                .orElseThrow(() -> new IllegalArgumentException("Não há nenhuma alteração desfeita para refazer."));

        switch (action) {
            case BudgetHistoryAction.ExpenseCreated created ->
                    budgetRepository.createExpense(account.id(), created.yearMonth(), created.created());
            case BudgetHistoryAction.ExpenseUpdated updated ->
                    budgetRepository.updateExpense(account.id(), updated.after());
            case BudgetHistoryAction.ExpenseDeleted deleted ->
                    budgetRepository.deleteExpense(account.id(), deleted.deleted().id());
            case BudgetHistoryAction.IncomeCreated created ->
                    budgetRepository.createIncome(account.id(), created.yearMonth(), created.created());
            case BudgetHistoryAction.IncomeUpdated updated ->
                    budgetRepository.updateIncome(account.id(), updated.after());
            case BudgetHistoryAction.IncomeDeleted deleted ->
                    budgetRepository.deleteIncome(account.id(), deleted.deleted().id());
        }

        notifyMutationListeners(account.id());
        YearMonth period = action.yearMonth() != null ? action.yearMonth() : fallbackPeriod;
        return getBudgetOverview(account, period != null ? period : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD);
    }

    private void notifyMutationListeners(String userId) {
        for (BudgetMutationListener listener : mutationListeners) {
            listener.onUserBudgetMutated(userId);
        }
    }
}
