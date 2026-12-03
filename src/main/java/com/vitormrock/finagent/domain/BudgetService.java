package com.vitormrock.finagent.domain;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Serviço de domínio para consulta, comparação de meses, cópia de contas fixas, lançamento
 * inteligente em lote e mutação transacional isolada por família, registrando cada alteração
 * na Lista Duplamente Encadeada (Undo/Redo) e notificando invalidação do cache da IA.
 */
@Service
public class BudgetService {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    public record ExpenseMutationResult(ExpenseEntry expense, BudgetOverview overview) {
    }

    public record IncomeMutationResult(IncomeEntry income, BudgetOverview overview) {
    }

    public record CopyFixedExpensesResult(
            YearMonth sourceYearMonth,
            YearMonth targetYearMonth,
            int copiedCount,
            BudgetOverview overview
    ) {
    }

    public record BatchIncomeDraft(
            String description,
            BigDecimal amount,
            String memberOrHouse,
            IncomeType type,
            Integer receiptDay,
            Boolean received
    ) {
    }

    public record BatchExpenseDraft(
            String description,
            BigDecimal amount,
            String memberOrHouse,
            Integer dueDay,
            ExpenseCategory category,
            Boolean recurring,
            Boolean paid
    ) {
    }

    public record BatchRegistrationResult(
            YearMonth yearMonth,
            List<IncomeEntry> createdIncomes,
            List<ExpenseEntry> createdExpenses,
            List<String> createdItemsSummary,
            BudgetOverview overview
    ) {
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

        MonthlyBudget rawBudget = budgetRepository.findByUserAndYearMonth(account.id(), yearMonth)
                .orElseGet(() -> new MonthlyBudget(yearMonth, List.of(), List.of()));

        // Ordena contas priorizando o que vence primeiro (dueDay ASC, sem vencimento ao final, estável)
        List<ExpenseEntry> sortedExpenses = rawBudget.expenses().stream()
                .sorted(Comparator.comparing(ExpenseEntry::dueDay, Comparator.nullsLast(Integer::compareTo)))
                .toList();

        MonthlyBudget sortedBudget = new MonthlyBudget(yearMonth, rawBudget.incomes(), sortedExpenses);
        BudgetCalculationReport report = budgetCalculatorService.calculate(
                sortedBudget,
                account.members(),
                account.splitMode()
        );
        HistoryState historyState = historyService.getState(account.id());
        return new BudgetOverview(
                account.displayName(),
                account.partnerName(),
                account.splitMode(),
                account.members(),
                sortedBudget,
                report,
                historyState
        );
    }

    @Transactional(readOnly = true)
    public MonthComparisonReport compareMonths(FamilyAccount account) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");

        List<MonthlyBudget> allBudgets = budgetRepository.findAllByUser(account.id()).stream()
                .filter(b -> !b.incomes().isEmpty() || b.expenses().stream().anyMatch(ExpenseEntry::active))
                .sorted(Comparator.comparing(MonthlyBudget::yearMonth))
                .toList();

        if (allBudgets.isEmpty()) {
            return new MonthComparisonReport(
                    account.splitMode(),
                    account.members(),
                    List.of(),
                    Money.ZERO,
                    Money.ZERO,
                    Money.ZERO,
                    null
            );
        }

        List<MonthComparisonReport.MonthComparisonItem> items = new ArrayList<>(allBudgets.size());
        BigDecimal sumIncome = Money.ZERO;
        BigDecimal sumExpenses = Money.ZERO;
        BigDecimal sumFreeBalance = Money.ZERO;
        BigDecimal previousFreeBalance = null;
        YearMonth bestMonth = null;
        BigDecimal bestFreeBalance = null;

        for (MonthlyBudget budget : allBudgets) {
            BudgetScenarioResult scenario = budgetCalculatorService.calculate(
                    budget,
                    account.members(),
                    account.splitMode()
            ).current();

            BigDecimal paidExpenses = Money.ZERO;
            BigDecimal pendingExpenses = Money.ZERO;
            int paidCount = 0;
            int pendingCount = 0;

            for (ExpenseEntry expense : budget.expenses()) {
                if (!expense.active()) {
                    continue;
                }
                if (expense.paid()) {
                    paidExpenses = paidExpenses.add(expense.amount());
                    paidCount++;
                } else {
                    pendingExpenses = pendingExpenses.add(expense.amount());
                    pendingCount++;
                }
            }

            BigDecimal delta = previousFreeBalance != null
                    ? scenario.freeBalance().subtract(previousFreeBalance)
                    : null;
            previousFreeBalance = scenario.freeBalance();

            if (bestFreeBalance == null || scenario.freeBalance().compareTo(bestFreeBalance) > 0) {
                bestFreeBalance = scenario.freeBalance();
                bestMonth = budget.yearMonth();
            }

            sumIncome = sumIncome.add(scenario.totalIncome());
            sumExpenses = sumExpenses.add(scenario.totalExpenses());
            sumFreeBalance = sumFreeBalance.add(scenario.freeBalance());

            items.add(new MonthComparisonReport.MonthComparisonItem(
                    budget.yearMonth(),
                    scenario.totalIncome(),
                    scenario.totalExpenses(),
                    paidExpenses,
                    pendingExpenses,
                    paidCount,
                    pendingCount,
                    scenario.freeBalance(),
                    delta,
                    scenario.memberShares()
            ));
        }

        int count = items.size();
        return new MonthComparisonReport(
                account.splitMode(),
                account.members(),
                items,
                Money.divideByCount(sumIncome, count),
                Money.divideByCount(sumExpenses, count),
                Money.divideByCount(sumFreeBalance, count),
                bestMonth
        );
    }

    @Transactional
    public BatchRegistrationResult registerBatchItems(
            FamilyAccount account,
            YearMonth yearMonth,
            List<BatchIncomeDraft> incomeDrafts,
            List<BatchExpenseDraft> expenseDrafts
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");

        List<BatchIncomeDraft> safeIncomes = incomeDrafts != null ? incomeDrafts : List.of();
        List<BatchExpenseDraft> safeExpenses = expenseDrafts != null ? expenseDrafts : List.of();

        if (safeIncomes.isEmpty() && safeExpenses.isEmpty()) {
            throw new IllegalArgumentException(
                    "Informe pelo menos uma entrada ou uma conta para registrar em lote."
            );
        }

        List<IncomeEntry> createdIncomes = new ArrayList<>();
        List<ExpenseEntry> createdExpenses = new ArrayList<>();
        List<String> summaryLines = new ArrayList<>();

        for (BatchIncomeDraft draft : safeIncomes) {
            if (draft == null || draft.description() == null || draft.description().isBlank()) {
                throw new IllegalArgumentException("Toda entrada em lote precisa ter uma descrição.");
            }
            if (draft.amount() == null || Money.scale(draft.amount()).compareTo(Money.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "O valor da entrada '" + draft.description().trim() + "' deve ser maior que zero."
                );
            }

            IncomeType effectiveType = draft.type() != null ? draft.type() : IncomeType.CASH;
            String resolvedMemberId = resolveMemberIdFromHint(
                    account,
                    draft.memberOrHouse(),
                    true,
                    effectiveType == IncomeType.FOOD_VOUCHER
            );
            PersonOwner owner = resolveOwnerForMember(account, resolvedMemberId, effectiveType);

            IncomeEntry toSave = new IncomeEntry(
                    "inc-" + UUID.randomUUID(),
                    draft.description().trim(),
                    Money.scale(draft.amount()),
                    null,
                    draft.receiptDay(),
                    effectiveType,
                    owner,
                    resolvedMemberId,
                    Boolean.TRUE.equals(draft.received()),
                    "Lançado em lote com a IA"
            );
            IncomeEntry saved = budgetRepository.createIncome(account.id(), yearMonth, toSave);
            createdIncomes.add(saved);

            String ownerLabel = account.resolveMemberName(saved.memberId());
            summaryLines.add("Entrada: " + saved.description() + " — " + formatBrl(saved.amount())
                    + " (" + ownerLabel + ")");
        }

        for (BatchExpenseDraft draft : safeExpenses) {
            if (draft == null || draft.description() == null || draft.description().isBlank()) {
                throw new IllegalArgumentException("Toda conta em lote precisa ter uma descrição.");
            }
            if (draft.amount() == null || Money.scale(draft.amount()).compareTo(Money.ZERO) <= 0) {
                throw new IllegalArgumentException(
                        "O valor da conta '" + draft.description().trim() + "' deve ser maior que zero."
                );
            }

            ExpenseCategory effectiveCategory = draft.category() != null
                    ? draft.category()
                    : inferCategoryFromDescription(draft.description());
            String resolvedMemberId = resolveMemberIdFromHint(account, draft.memberOrHouse(), false, false);
            boolean effectiveRecurring = draft.recurring() != null
                    ? draft.recurring()
                    : effectiveCategory != ExpenseCategory.COMPRAS_PARCELAMENTOS;

            ExpenseEntry toSave = new ExpenseEntry(
                    "exp-" + UUID.randomUUID(),
                    draft.description().trim(),
                    Money.scale(draft.amount()),
                    effectiveCategory,
                    ExpenseScope.UNIFIED,
                    resolvedMemberId,
                    draft.dueDay(),
                    effectiveRecurring,
                    Boolean.TRUE.equals(draft.paid()),
                    true,
                    false,
                    "Lançado em lote com a IA"
            );
            ExpenseEntry saved = budgetRepository.createExpense(account.id(), yearMonth, toSave);
            createdExpenses.add(saved);

            String ownerLabel = account.resolveMemberName(saved.memberId());
            String dueSuffix = saved.dueDay() != null ? " • vence dia " + saved.dueDay() : "";
            summaryLines.add("Conta: " + saved.description() + " — " + formatBrl(saved.amount())
                    + dueSuffix + " (" + ownerLabel + ")");
        }

        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.BatchItemsRegistered(yearMonth, createdIncomes, createdExpenses)
        );
        notifyMutationListeners(account.id());

        BudgetOverview overview = getBudgetOverview(account, yearMonth);
        return new BatchRegistrationResult(yearMonth, createdIncomes, createdExpenses, summaryLines, overview);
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
        return updateExpense(account, id, amount, paid, description, note, excludeInProjection, null, false, null, null);
    }

    @Transactional
    public ExpenseMutationResult updateExpense(
            FamilyAccount account,
            String id,
            BigDecimal amount,
            Boolean paid,
            String description,
            String note,
            Boolean excludeInProjection,
            String memberId,
            boolean memberSelectionProvided,
            Integer dueDay,
            Boolean recurring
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

        String updatedMemberId = before.memberId();
        ExpenseScope updatedScope = before.scope();
        if (memberSelectionProvided) {
            updatedMemberId = normalizeAndValidateMemberId(account, memberId);
            updatedScope = ExpenseScope.UNIFIED;
        }

        Integer updatedDueDay = dueDay != null ? (dueDay == 0 ? null : dueDay) : before.dueDay();
        boolean updatedRecurring = recurring != null ? recurring : before.recurring();

        ExpenseEntry updatedExpense = new ExpenseEntry(
                before.id(),
                updatedDescription,
                updatedAmount,
                before.category(),
                updatedScope,
                updatedMemberId,
                updatedDueDay,
                updatedRecurring,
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
        return updateIncome(account, id, amount, received, description, note, null, false, null);
    }

    @Transactional
    public IncomeMutationResult updateIncome(
            FamilyAccount account,
            String id,
            BigDecimal amount,
            Boolean received,
            String description,
            String note,
            String memberId,
            boolean memberSelectionProvided,
            Integer receiptDay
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
        Integer updatedReceiptDay = receiptDay != null ? (receiptDay == 0 ? null : receiptDay) : before.receiptDay();

        String updatedMemberId = before.memberId();
        PersonOwner updatedOwner = before.owner();
        if (memberSelectionProvided) {
            updatedMemberId = normalizeAndValidateMemberId(account, memberId);
            updatedOwner = resolveOwnerForMember(account, updatedMemberId, before.type());
        }

        IncomeEntry updatedIncome = new IncomeEntry(
                before.id(),
                updatedDescription,
                updatedAmount,
                before.originalAmount(),
                updatedReceiptDay,
                before.type(),
                updatedOwner,
                updatedMemberId,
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
        return createExpense(
                account,
                yearMonth,
                description,
                amount,
                category,
                scope,
                null,
                null,
                null,
                paid,
                excludeInProjection,
                note
        );
    }

    @Transactional
    public ExpenseMutationResult createExpense(
            FamilyAccount account,
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseScope scope,
            String memberId,
            Integer dueDay,
            Boolean recurring,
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

        String resolvedMemberId = normalizeAndValidateMemberId(account, memberId);
        ExpenseScope effectiveScope = scope != null ? scope : ExpenseScope.UNIFIED;
        if (resolvedMemberId == null && effectiveScope != ExpenseScope.UNIFIED) {
            if (effectiveScope == ExpenseScope.USER_SHARE && !account.members().isEmpty()) {
                resolvedMemberId = account.members().getFirst().id();
            } else if (effectiveScope == ExpenseScope.MOTHER_SHARE && account.members().size() >= 2) {
                resolvedMemberId = account.members().get(1).id();
            }
        }

        boolean effectiveRecurring = recurring != null ? recurring : !excludeInProjection;

        ExpenseEntry newExpense = new ExpenseEntry(
                "exp-" + UUID.randomUUID(),
                trimmedDescription,
                Money.scale(amount),
                category != null ? category : ExpenseCategory.MORADIA_ESSENCIAIS,
                effectiveScope,
                resolvedMemberId,
                dueDay,
                effectiveRecurring,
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
        return createIncome(account, yearMonth, description, amount, type, owner, null, null, received, note);
    }

    @Transactional
    public IncomeMutationResult createIncome(
            FamilyAccount account,
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            IncomeType type,
            PersonOwner owner,
            String memberId,
            Integer receiptDay,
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

        IncomeType effectiveType = type != null ? type : IncomeType.CASH;
        boolean explicitHouse = memberId != null && FamilyAccount.HOUSE_SHARED_KEY.equalsIgnoreCase(memberId.trim());
        String resolvedMemberId = normalizeAndValidateMemberId(account, memberId);

        if (resolvedMemberId == null && !explicitHouse && owner != null) {
            if (owner == PersonOwner.USER && !account.members().isEmpty()) {
                resolvedMemberId = account.members().getFirst().id();
            } else if (owner == PersonOwner.MOTHER && account.members().size() >= 2) {
                resolvedMemberId = account.members().get(1).id();
            }
        } else if (resolvedMemberId == null && !explicitHouse && owner == null && effectiveType == IncomeType.CASH) {
            if (!account.members().isEmpty()) {
                resolvedMemberId = account.members().getFirst().id();
            }
        }

        PersonOwner effectiveOwner = owner != null
                ? owner
                : resolveOwnerForMember(account, resolvedMemberId, effectiveType);

        IncomeEntry newIncome = new IncomeEntry(
                "inc-" + UUID.randomUUID(),
                trimmedDescription,
                Money.scale(amount),
                null,
                receiptDay,
                effectiveType,
                effectiveOwner,
                resolvedMemberId,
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
    public CopyFixedExpensesResult copyFixedExpensesFromPreviousMonth(
            FamilyAccount account,
            YearMonth targetYearMonth
    ) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(targetYearMonth, "Target YearMonth must not be null");

        YearMonth sourceYearMonth = targetYearMonth.minusMonths(1);
        MonthlyBudget sourceBudget = budgetRepository.findByUserAndYearMonth(account.id(), sourceYearMonth)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Não há contas cadastradas no mês anterior (" + sourceYearMonth + ") para copiar."
                ));

        List<ExpenseEntry> sourceFixed = sourceBudget.expenses().stream()
                .filter(ExpenseEntry::active)
                .filter(ExpenseEntry::recurring)
                .toList();

        if (sourceFixed.isEmpty()) {
            throw new IllegalArgumentException(
                    "Nenhuma conta fixa foi encontrada no mês anterior (" + sourceYearMonth + ")."
            );
        }

        MonthlyBudget targetBudget = budgetRepository.findByUserAndYearMonth(account.id(), targetYearMonth)
                .orElseGet(() -> new MonthlyBudget(targetYearMonth, List.of(), List.of()));

        Set<String> existingKeys = new HashSet<>();
        for (ExpenseEntry existing : targetBudget.expenses()) {
            if (existing.active()) {
                existingKeys.add(dedupKey(existing.description(), existing.memberId()));
            }
        }

        List<ExpenseEntry> createdList = new ArrayList<>();
        for (ExpenseEntry source : sourceFixed) {
            String validMemberId = (source.memberId() != null && account.findMemberById(source.memberId()).isPresent())
                    ? source.memberId()
                    : null;
            String key = dedupKey(source.description(), validMemberId);
            if (!existingKeys.add(key)) {
                continue;
            }

            ExpenseEntry copy = new ExpenseEntry(
                    "exp-" + UUID.randomUUID(),
                    source.description(),
                    source.amount(),
                    source.category(),
                    source.scope(),
                    validMemberId,
                    source.dueDay(),
                    true,
                    false, // Sempre desmarcada como não paga no mês novo
                    true,
                    source.excludeInProjection(),
                    source.note()
            );
            createdList.add(budgetRepository.createExpense(account.id(), targetYearMonth, copy));
        }

        if (createdList.isEmpty()) {
            throw new IllegalArgumentException("Todas as contas fixas do mês passado já estão lançadas neste mês.");
        }

        historyService.recordAction(
                account.id(),
                new BudgetHistoryAction.FixedExpensesCopied(targetYearMonth, createdList)
        );
        notifyMutationListeners(account.id());

        BudgetOverview recalculated = getBudgetOverview(account, targetYearMonth);
        return new CopyFixedExpensesResult(sourceYearMonth, targetYearMonth, createdList.size(), recalculated);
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
            case BudgetHistoryAction.FixedExpensesCopied copied -> {
                for (ExpenseEntry item : copied.copiedExpenses()) {
                    budgetRepository.deleteExpense(account.id(), item.id());
                }
            }
            case BudgetHistoryAction.BatchItemsRegistered batch -> {
                for (ExpenseEntry item : batch.createdExpenses()) {
                    budgetRepository.deleteExpense(account.id(), item.id());
                }
                for (IncomeEntry item : batch.createdIncomes()) {
                    budgetRepository.deleteIncome(account.id(), item.id());
                }
            }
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
            case BudgetHistoryAction.FixedExpensesCopied copied -> {
                for (ExpenseEntry item : copied.copiedExpenses()) {
                    budgetRepository.createExpense(account.id(), copied.yearMonth(), item);
                }
            }
            case BudgetHistoryAction.BatchItemsRegistered batch -> {
                for (IncomeEntry item : batch.createdIncomes()) {
                    budgetRepository.createIncome(account.id(), batch.yearMonth(), item);
                }
                for (ExpenseEntry item : batch.createdExpenses()) {
                    budgetRepository.createExpense(account.id(), batch.yearMonth(), item);
                }
            }
        }

        notifyMutationListeners(account.id());
        YearMonth period = action.yearMonth() != null ? action.yearMonth() : fallbackPeriod;
        return getBudgetOverview(account, period != null ? period : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD);
    }

    /**
     * Resolve o ID de um morador a partir de texto livre da IA/usuário (ex: "Vitor", "Mãe Leda",
     * "Mãe", "Meu", "Da Casa"). Retorna null quando for compartilhado ("Da Casa").
     */
    public String resolveMemberIdFromHint(
            FamilyAccount account,
            String rawHint,
            boolean isIncome,
            boolean isFoodVoucher
    ) {
        if (rawHint == null || rawHint.isBlank()) {
            if (isIncome && !isFoodVoucher && !account.members().isEmpty()) {
                return account.members().getFirst().id();
            }
            return null;
        }

        String trimmed = rawHint.trim();
        if (account.findMemberById(trimmed).isPresent()) {
            return trimmed;
        }

        String normalized = normalizeText(trimmed);
        if (normalized.equals("da casa")
                || normalized.equals("casa")
                || normalized.equals("house")
                || normalized.equals("unified")
                || normalized.equals("compartilhada")
                || normalized.equals("compartilhado")
                || normalized.equals("todos")
                || normalized.equals("ambos")) {
            return null;
        }

        if ((normalized.equals("meu")
                || normalized.equals("minha")
                || normalized.equals("eu")
                || normalized.equals("voce")
                || normalized.equals("user")
                || normalized.equals("user_share")) && !account.members().isEmpty()) {
            return account.members().getFirst().id();
        }

        for (FamilyMember member : account.members()) {
            if (normalizeText(member.name()).equals(normalized)) {
                return member.id();
            }
        }

        for (FamilyMember member : account.members()) {
            String memberNorm = normalizeText(member.name());
            if (memberNorm.contains(normalized) || normalized.contains(memberNorm)) {
                return member.id();
            }
        }

        if ((normalized.contains("mae") || normalized.equals("mother") || normalized.equals("mother_share"))
                && account.members().size() >= 2) {
            return account.members().get(1).id();
        }

        return isIncome && !isFoodVoucher && !account.members().isEmpty()
                ? account.members().getFirst().id()
                : null;
    }

    private ExpenseCategory inferCategoryFromDescription(String description) {
        String norm = normalizeText(description);
        if (norm.contains("mercado") || norm.contains("comida") || norm.contains("feira")
                || norm.contains("supermercado") || norm.contains("padaria") || norm.contains("acougue")) {
            return ExpenseCategory.ALIMENTACAO;
        }
        if (norm.contains("dentista") || norm.contains("farmacia") || norm.contains("remedio")
                || norm.contains("academia") || norm.contains("medico") || norm.contains("saude")
                || norm.contains("barbeiro") || norm.contains("youtube") || norm.contains("streaming")) {
            return ExpenseCategory.SAUDE_ROTINA;
        }
        if (norm.contains("parcela") || norm.contains("cartao") || norm.contains("compra")
                || norm.contains("roupa") || norm.contains("loja")) {
            return ExpenseCategory.COMPRAS_PARCELAMENTOS;
        }
        return ExpenseCategory.MORADIA_ESSENCIAIS;
    }

    private String normalizeAndValidateMemberId(FamilyAccount account, String rawMemberId) {
        if (rawMemberId == null) {
            return null;
        }
        String trimmed = rawMemberId.trim();
        if (trimmed.isEmpty() || FamilyAccount.HOUSE_SHARED_KEY.equalsIgnoreCase(trimmed)) {
            return null;
        }
        if (account.findMemberById(trimmed).isEmpty()) {
            throw new ResourceNotFoundException("Morador", trimmed);
        }
        return trimmed;
    }

    private PersonOwner resolveOwnerForMember(FamilyAccount account, String memberId, IncomeType type) {
        if (type == IncomeType.FOOD_VOUCHER && memberId == null) {
            return PersonOwner.BENEFIT;
        }
        if (memberId == null) {
            return PersonOwner.HOUSE;
        }
        if (!account.members().isEmpty() && account.members().getFirst().id().equals(memberId)) {
            return PersonOwner.USER;
        }
        if (account.members().size() >= 2 && account.members().get(1).id().equals(memberId)) {
            return PersonOwner.MOTHER;
        }
        return PersonOwner.USER;
    }

    private String dedupKey(String description, String memberId) {
        return normalizeText(description) + "::" + (memberId == null ? "HOUSE" : memberId);
    }

    private String normalizeText(String text) {
        return Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    private String formatBrl(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(PT_BR));
        return "R$ " + df.format(Money.scale(value));
    }

    private void notifyMutationListeners(String userId) {
        for (BudgetMutationListener listener : mutationListeners) {
            listener.onUserBudgetMutated(userId);
        }
    }
}
