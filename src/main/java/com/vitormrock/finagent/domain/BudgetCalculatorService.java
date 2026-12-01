package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Serviço de domínio puro responsável pela matemática do orçamento unificado:
 * 1. Consolidação de entradas em dinheiro + Vale Alimentação (VA).
 * 2. Abatimento prioritário de despesas ALIMENTACAO pelo VA (excedente sai do dinheiro).
 * 3. Cálculo da sobra livre mensal e divisão 50/50 com BigDecimal (escala 2, HALF_UP).
 * 4. Projeção futura excluindo despesas com excludeInProjection = true.
 */
@Service
public class BudgetCalculatorService {

    public BudgetCalculationReport calculate(MonthlyBudget budget) {
        Objects.requireNonNull(budget, "MonthlyBudget must not be null");

        List<ExpenseEntry> activeExpenses = budget.expenses().stream()
                .filter(ExpenseEntry::active)
                .toList();

        BudgetScenarioResult current = calculateScenario(budget.incomes(), activeExpenses);

        // Regra 6: Projeção excluindo despesas marcadas como excludeInProjection = true
        BigDecimal excludedInstallmentsTotal = activeExpenses.stream()
                .filter(ExpenseEntry::excludeInProjection)
                .map(ExpenseEntry::amount)
                .reduce(Money.ZERO, BigDecimal::add);

        List<ExpenseEntry> projectedExpenseEntries = activeExpenses.stream()
                .filter(expense -> !expense.excludeInProjection())
                .toList();

        BudgetScenarioResult projected = calculateScenario(budget.incomes(), projectedExpenseEntries);

        BigDecimal monthlyGainPerPerson = projected.splitEach().subtract(current.splitEach());

        ProjectionSummary projectionSummary = new ProjectionSummary(
                excludedInstallmentsTotal,
                projected.totalExpenses(),
                projected.freeBalance(),
                projected.splitEach(),
                projected.userShare(),
                projected.motherShare(),
                monthlyGainPerPerson
        );

        return new BudgetCalculationReport(budget.yearMonth(), current, projectionSummary);
    }

    private BudgetScenarioResult calculateScenario(List<IncomeEntry> incomes, List<ExpenseEntry> expenses) {
        // Regra 1: Renda Total = Soma das Entradas em Dinheiro + Benefício (Vale Alimentação)
        BigDecimal cashIncome = Money.ZERO;
        BigDecimal foodVoucherIncome = Money.ZERO;

        for (IncomeEntry income : incomes) {
            switch (income.type()) {
                case CASH -> cashIncome = cashIncome.add(income.amount());
                case FOOD_VOUCHER -> foodVoucherIncome = foodVoucherIncome.add(income.amount());
            }
        }
        BigDecimal totalIncome = cashIncome.add(foodVoucherIncome);

        // Agrupa subtotais, escopos e separa categoria ALIMENTACAO para aplicar a regra do VA
        BigDecimal foodExpenses = Money.ZERO;
        BigDecimal nonFoodExpenses = Money.ZERO;
        BigDecimal unifiedExpenses = Money.ZERO;
        BigDecimal userPersonalExpenses = Money.ZERO;
        BigDecimal motherPersonalExpenses = Money.ZERO;

        Map<ExpenseGroup, BigDecimal> subtotalsByGroup = new EnumMap<>(ExpenseGroup.class);
        for (ExpenseGroup group : ExpenseGroup.values()) {
            subtotalsByGroup.put(group, Money.ZERO);
        }

        for (ExpenseEntry expense : expenses) {
            BigDecimal amount = expense.amount();

            if (expense.category() == ExpenseCategory.ALIMENTACAO) {
                foodExpenses = foodExpenses.add(amount);
            } else {
                nonFoodExpenses = nonFoodExpenses.add(amount);
            }

            ExpenseGroup group = expense.category().getGroup();
            subtotalsByGroup.put(group, subtotalsByGroup.get(group).add(amount));

            switch (expense.scope()) {
                case UNIFIED -> unifiedExpenses = unifiedExpenses.add(amount);
                case USER_SHARE -> userPersonalExpenses = userPersonalExpenses.add(amount);
                case MOTHER_SHARE -> motherPersonalExpenses = motherPersonalExpenses.add(amount);
            }
        }

        // Regra 2: O VA cobre prioritariamente despesas de ALIMENTACAO; o que exceder sai do caixa em dinheiro
        BigDecimal coveredByVoucher = foodVoucherIncome.min(foodExpenses);
        BigDecimal foodPaidFromCash = foodExpenses.subtract(coveredByVoucher);
        BigDecimal remainingVoucher = foodVoucherIncome.subtract(coveredByVoucher);

        FoodVoucherAllocation foodVoucherAllocation = new FoodVoucherAllocation(
                foodVoucherIncome,
                foodExpenses,
                coveredByVoucher,
                foodPaidFromCash,
                remainingVoucher
        );

        // Regra 3: Total de Despesas = Soma de todas as despesas ativas consideradas no cenário
        BigDecimal totalExpenses = foodExpenses.add(nonFoodExpenses);
        BigDecimal cashExpenses = nonFoodExpenses.add(foodPaidFromCash);

        // Regra 4: Sobra Livre Mensal = Renda Total - Total de Despesas
        BigDecimal freeBalance = totalIncome.subtract(totalExpenses);
        BigDecimal freeCashBalance = cashIncome.subtract(cashExpenses);

        // Regra 5: Divisão 50/50 = Sobra Livre unificada dividida por 2 (HALF_UP, escala 2)
        BigDecimal unifiedFreeBalance = totalIncome.subtract(unifiedExpenses);
        BigDecimal splitEach = Money.divideByTwo(unifiedFreeBalance);
        BigDecimal userShare = splitEach.subtract(userPersonalExpenses);
        BigDecimal motherShare = splitEach.subtract(motherPersonalExpenses);

        BigDecimal commitmentPercentage = Money.percentage(totalExpenses, totalIncome);

        return new BudgetScenarioResult(
                cashIncome,
                foodVoucherIncome,
                totalIncome,
                totalExpenses,
                cashExpenses,
                freeBalance,
                freeCashBalance,
                splitEach,
                userShare,
                motherShare,
                commitmentPercentage,
                foodVoucherAllocation,
                subtotalsByGroup
        );
    }
}
