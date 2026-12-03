package com.vitormrock.finagent.domain;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serviço de domínio responsável pelas simulações financeiras isoladas por família/usuário:
 * 1. Simulador "Cabe no Bolso?" com semáforo SAFE, CAUTION e DANGER.
 * 2. Simulador de planos futuros com divisão 50/30/20 sobre o ganho extra.
 */
@Service
public class BudgetSimulatorService {

    public static final YearMonth DEFAULT_REFERENCE_PERIOD = YearMonth.of(2026, 11);

    private final BudgetRepository budgetRepository;
    private final BudgetCalculatorService calculatorService;
    private final FamilyAccountRepository accountRepository;

    public BudgetSimulatorService(BudgetRepository budgetRepository, BudgetCalculatorService calculatorService) {
        this(budgetRepository, calculatorService, null);
    }

    @Autowired
    public BudgetSimulatorService(
            BudgetRepository budgetRepository,
            BudgetCalculatorService calculatorService,
            FamilyAccountRepository accountRepository
    ) {
        this.budgetRepository = Objects.requireNonNull(budgetRepository);
        this.calculatorService = Objects.requireNonNull(calculatorService);
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public PurchaseSimulationResult simulatePurchase(
            String userId,
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            ExpenseScope scope
    ) {
        Objects.requireNonNull(userId, "UserId must not be null");
        YearMonth effectivePeriod = yearMonth != null ? yearMonth : DEFAULT_REFERENCE_PERIOD;
        ExpenseScope effectiveScope = scope != null ? scope : ExpenseScope.USER_SHARE;
        String effectiveDescription = (description == null || description.isBlank())
                ? "Compra simulada"
                : description.trim();
        BigDecimal scaledAmount = Money.scale(amount);

        Optional<FamilyAccount> maybeAccount = accountRepository != null
                ? accountRepository.findById(userId)
                : Optional.empty();
        List<FamilyMember> members = maybeAccount.map(FamilyAccount::members).orElse(null);
        SplitMode splitMode = maybeAccount.map(FamilyAccount::splitMode).orElse(SplitMode.CAIXA_UNICO);

        MonthlyBudget budget = budgetRepository.findByUserAndYearMonth(userId, effectivePeriod)
                .orElseGet(() -> new MonthlyBudget(effectivePeriod, List.of(), List.of()));

        BudgetScenarioResult before = calculatorService.calculate(budget, members, splitMode).current();

        String simulatedMemberId = null;
        if (members != null && !members.isEmpty()) {
            if (effectiveScope == ExpenseScope.USER_SHARE) {
                simulatedMemberId = members.getFirst().id();
            } else if (effectiveScope == ExpenseScope.MOTHER_SHARE && members.size() >= 2) {
                simulatedMemberId = members.get(1).id();
            }
        }

        List<ExpenseEntry> simulatedExpenses = new ArrayList<>(budget.expenses());
        simulatedExpenses.add(new ExpenseEntry(
                "sim-purchase",
                effectiveDescription,
                scaledAmount,
                ExpenseCategory.COMPRAS_PARCELAMENTOS,
                effectiveScope,
                simulatedMemberId,
                null,
                false,
                false,
                true,
                false,
                ""
        ));

        BudgetScenarioResult after = calculatorService.calculate(
                new MonthlyBudget(effectivePeriod, budget.incomes(), simulatedExpenses),
                members,
                splitMode
        ).current();

        BigDecimal balanceBefore = switch (effectiveScope) {
            case USER_SHARE -> before.userShare();
            case MOTHER_SHARE -> before.motherShare();
            case UNIFIED -> before.freeBalance();
        };

        BigDecimal balanceAfter = switch (effectiveScope) {
            case USER_SHARE -> after.userShare();
            case MOTHER_SHARE -> after.motherShare();
            case UNIFIED -> after.freeBalance();
        };

        BigDecimal compromisedPct = balanceBefore.compareTo(Money.ZERO) <= 0
                ? Money.HUNDRED
                : Money.percentage(scaledAmount, balanceBefore);

        PurchaseSemaphore semaphore;
        String recommendation;
        if (balanceAfter.compareTo(Money.ZERO) < 0 || compromisedPct.compareTo(Money.FIFTY) > 0) {
            semaphore = PurchaseSemaphore.DANGER;
            recommendation = balanceAfter.compareTo(Money.ZERO) < 0
                    ? "Essa compra passa do valor livre que vocês têm hoje. Vale esperar o próximo mês ou combinar juntos."
                    : "Essa compra usa mais da metade do dinheiro livre. Só vale seguir se for algo realmente urgente.";
        } else if (compromisedPct.compareTo(Money.TWENTY) > 0) {
            semaphore = PurchaseSemaphore.CAUTION;
            recommendation = "Cabe no bolso, mas usa uma fatia importante do que sobrou. Bom seguir com cuidado.";
        } else {
            semaphore = PurchaseSemaphore.SAFE;
            recommendation = "Cabe tranquilo no bolso! Usa até 20% do valor livre e mantém o mês leve.";
        }

        return new PurchaseSimulationResult(
                effectivePeriod,
                effectiveDescription,
                scaledAmount,
                effectiveScope,
                semaphore,
                balanceBefore,
                balanceAfter,
                compromisedPct,
                after.freeBalance(),
                after.userShare(),
                after.motherShare(),
                recommendation
        );
    }

    @Transactional(readOnly = true)
    public SalarySimulationResult simulateSalaryIncrease(
            String userId,
            YearMonth yearMonth,
            BigDecimal newUserSalary,
            BigDecimal newMotherCashIncome,
            boolean removeBankDiscount,
            boolean excludeInstallments
    ) {
        Objects.requireNonNull(userId, "UserId must not be null");
        YearMonth effectivePeriod = yearMonth != null ? yearMonth : DEFAULT_REFERENCE_PERIOD;
        BigDecimal scaledNewUserSalary = Money.scale(newUserSalary);

        Optional<FamilyAccount> maybeAccount = accountRepository != null
                ? accountRepository.findById(userId)
                : Optional.empty();
        List<FamilyMember> members = maybeAccount.map(FamilyAccount::members).orElse(null);
        SplitMode splitMode = maybeAccount.map(FamilyAccount::splitMode).orElse(SplitMode.CAIXA_UNICO);
        String firstMemberId = (members != null && !members.isEmpty()) ? members.getFirst().id() : null;
        String secondMemberId = (members != null && members.size() >= 2) ? members.get(1).id() : null;

        MonthlyBudget budget = budgetRepository.findByUserAndYearMonth(userId, effectivePeriod)
                .orElseGet(() -> new MonthlyBudget(effectivePeriod, List.of(), List.of()));

        BudgetScenarioResult current = calculatorService.calculate(budget, members, splitMode).current();

        BigDecimal currentUserCash = Money.ZERO;
        BigDecimal currentMotherCash = Money.ZERO;
        BigDecimal bankDiscountBonus = Money.ZERO;

        for (IncomeEntry income : budget.incomes()) {
            if (income.type() == IncomeType.CASH) {
                boolean isFirstMember = (firstMemberId != null && firstMemberId.equals(income.memberId()))
                        || (income.memberId() == null && income.owner() == PersonOwner.USER);
                boolean isSecondMember = (secondMemberId != null && secondMemberId.equals(income.memberId()))
                        || (income.memberId() == null && income.owner() == PersonOwner.MOTHER);

                if (isFirstMember) {
                    currentUserCash = currentUserCash.add(income.amount());
                } else if (isSecondMember) {
                    currentMotherCash = currentMotherCash.add(income.amount());
                }
                if (removeBankDiscount && income.originalAmount() != null
                        && income.originalAmount().compareTo(income.amount()) > 0) {
                    bankDiscountBonus = bankDiscountBonus.add(income.originalAmount().subtract(income.amount()));
                }
            }
        }

        BigDecimal otherCash = current.cashIncome()
                .subtract(currentUserCash)
                .subtract(currentMotherCash);

        BigDecimal effectiveMotherCash = (newMotherCashIncome != null
                ? Money.scale(newMotherCashIncome)
                : currentMotherCash).add(bankDiscountBonus);

        List<IncomeEntry> simulatedIncomes = new ArrayList<>();
        simulatedIncomes.add(new IncomeEntry(
                "sim-inc-user",
                "Sua Renda Simulada",
                scaledNewUserSalary,
                null,
                1,
                IncomeType.CASH,
                PersonOwner.USER,
                firstMemberId,
                false,
                ""
        ));
        simulatedIncomes.add(new IncomeEntry(
                "sim-inc-mother",
                "Renda Familiar Simulada",
                effectiveMotherCash.add(otherCash),
                null,
                1,
                IncomeType.CASH,
                PersonOwner.MOTHER,
                secondMemberId,
                false,
                ""
        ));
        if (current.foodVoucherIncome().compareTo(Money.ZERO) > 0) {
            simulatedIncomes.add(new IncomeEntry(
                    "sim-inc-va",
                    "Vale Alimentação",
                    current.foodVoucherIncome(),
                    null,
                    null,
                    IncomeType.FOOD_VOUCHER,
                    PersonOwner.BENEFIT,
                    null,
                    true,
                    ""
            ));
        }

        List<ExpenseEntry> simulatedExpenses = budget.expenses().stream()
                .filter(ExpenseEntry::active)
                .filter(expense -> !(excludeInstallments && expense.excludeInProjection()))
                .toList();

        BudgetScenarioResult simulated = calculatorService.calculate(
                new MonthlyBudget(effectivePeriod, simulatedIncomes, simulatedExpenses),
                members,
                splitMode
        ).current();

        BigDecimal totalExtraGain = simulated.freeBalance().subtract(current.freeBalance());
        BigDecimal userExtraGain = simulated.userShare().subtract(current.userShare()).max(Money.ZERO);

        BigDecimal emergency50 = Money.multiply(userExtraGain, Money.RATIO_50);
        BigDecimal emergencyAnnual = Money.multiply(emergency50, Money.TWELVE);
        BigDecimal goals30 = Money.multiply(userExtraGain, Money.RATIO_30);
        BigDecimal leisure20 = Money.multiply(userExtraGain, Money.RATIO_20);

        SalaryAllocationPlan allocationPlan = new SalaryAllocationPlan(
                userExtraGain,
                emergency50,
                emergencyAnnual,
                goals30,
                leisure20
        );

        return new SalarySimulationResult(
                effectivePeriod,
                currentUserCash,
                scaledNewUserSalary,
                simulated.totalIncome(),
                simulated.totalExpenses(),
                current.freeBalance(),
                simulated.freeBalance(),
                current.userShare(),
                simulated.userShare(),
                simulated.motherShare(),
                totalExtraGain,
                userExtraGain,
                allocationPlan
        );
    }
}
