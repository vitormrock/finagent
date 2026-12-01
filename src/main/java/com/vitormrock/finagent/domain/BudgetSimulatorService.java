package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Serviço de domínio responsável pelas simulações financeiras sem persistir alterações:
 * 1. Simulador "Posso Comprar?" com semáforo SAFE, CAUTION e DANGER.
 * 2. Simulador de aumento de salário futuro com plano 50/30/20 sobre a sobra extra.
 */
@Service
public class BudgetSimulatorService {

    public static final YearMonth DEFAULT_REFERENCE_PERIOD = YearMonth.of(2026, 11);

    private final BudgetRepository budgetRepository;
    private final BudgetCalculatorService calculatorService;

    public BudgetSimulatorService(BudgetRepository budgetRepository, BudgetCalculatorService calculatorService) {
        this.budgetRepository = Objects.requireNonNull(budgetRepository);
        this.calculatorService = Objects.requireNonNull(calculatorService);
    }

    @Transactional(readOnly = true)
    public PurchaseSimulationResult simulatePurchase(
            YearMonth yearMonth,
            String description,
            BigDecimal amount,
            ExpenseScope scope
    ) {
        YearMonth effectivePeriod = yearMonth != null ? yearMonth : DEFAULT_REFERENCE_PERIOD;
        ExpenseScope effectiveScope = scope != null ? scope : ExpenseScope.USER_SHARE;
        String effectiveDescription = (description == null || description.isBlank())
                ? "Compra simulada"
                : description.trim();
        BigDecimal scaledAmount = Money.scale(amount);

        MonthlyBudget budget = budgetRepository.findByYearMonth(effectivePeriod)
                .orElseThrow(() -> new BudgetNotFoundException(effectivePeriod));

        BudgetScenarioResult before = calculatorService.calculate(budget).current();

        List<ExpenseEntry> simulatedExpenses = new ArrayList<>(budget.expenses());
        simulatedExpenses.add(new ExpenseEntry(
                "sim-purchase",
                effectiveDescription,
                scaledAmount,
                ExpenseCategory.COMPRAS_PARCELAMENTOS,
                effectiveScope,
                false,
                true,
                false,
                ""
        ));

        BudgetScenarioResult after = calculatorService.calculate(
                new MonthlyBudget(effectivePeriod, budget.incomes(), simulatedExpenses)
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

        // Regra do semáforo: DANGER se saldo ficar negativo ou comprometer > 50%; CAUTION > 20%; SAFE <= 20%
        PurchaseSemaphore semaphore;
        String recommendation;
        if (balanceAfter.compareTo(Money.ZERO) < 0 || compromisedPct.compareTo(Money.FIFTY) > 0) {
            semaphore = PurchaseSemaphore.DANGER;
            recommendation = balanceAfter.compareTo(Money.ZERO) < 0
                    ? "Compra estoura o saldo disponível do mês. Recomendado adiar ou renegociar."
                    : "Compra consome mais da metade da sobra disponível. Só avance se for prioridade essencial.";
        } else if (compromisedPct.compareTo(Money.TWENTY) > 0) {
            semaphore = PurchaseSemaphore.CAUTION;
            recommendation = "Cabe no orçamento, mas exige atenção pois compromete parcela relevante da sobra.";
        } else {
            semaphore = PurchaseSemaphore.SAFE;
            recommendation = "Compra saudável! Compromete até 20% da sobra e mantém o orçamento folgado.";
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
            YearMonth yearMonth,
            BigDecimal newUserSalary,
            BigDecimal newMotherCashIncome,
            boolean removeBankDiscount,
            boolean excludeInstallments
    ) {
        YearMonth effectivePeriod = yearMonth != null ? yearMonth : DEFAULT_REFERENCE_PERIOD;
        BigDecimal scaledNewUserSalary = Money.scale(newUserSalary);

        MonthlyBudget budget = budgetRepository.findByYearMonth(effectivePeriod)
                .orElseThrow(() -> new BudgetNotFoundException(effectivePeriod));

        BudgetScenarioResult current = calculatorService.calculate(budget).current();

        BigDecimal currentUserCash = Money.ZERO;
        BigDecimal currentMotherCash = Money.ZERO;
        BigDecimal bankDiscountBonus = Money.ZERO;

        for (IncomeEntry income : budget.incomes()) {
            if (income.type() == IncomeType.CASH) {
                if (income.owner() == PersonOwner.USER) {
                    currentUserCash = currentUserCash.add(income.amount());
                } else if (income.owner() == PersonOwner.MOTHER) {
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
                "Salário Futuro Simulado",
                scaledNewUserSalary,
                null,
                1,
                IncomeType.CASH,
                PersonOwner.USER,
                false,
                ""
        ));
        simulatedIncomes.add(new IncomeEntry(
                "sim-inc-mother",
                "Renda Mãe Simulada",
                effectiveMotherCash.add(otherCash),
                null,
                1,
                IncomeType.CASH,
                PersonOwner.MOTHER,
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
                    true,
                    ""
            ));
        }

        List<ExpenseEntry> simulatedExpenses = budget.expenses().stream()
                .filter(ExpenseEntry::active)
                .filter(expense -> !(excludeInstallments && expense.excludeInProjection()))
                .toList();

        BudgetScenarioResult simulated = calculatorService.calculate(
                new MonthlyBudget(effectivePeriod, simulatedIncomes, simulatedExpenses)
        ).current();

        BigDecimal totalExtraGain = simulated.freeBalance().subtract(current.freeBalance());
        BigDecimal userExtraGain = simulated.userShare().subtract(current.userShare()).max(Money.ZERO);

        // Regra 50/30/20 sobre a sobra extra mensal individual (50% Reserva, 30% Metas/Parcelas, 20% Lazer)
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
