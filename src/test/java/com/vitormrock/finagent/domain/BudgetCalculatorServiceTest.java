package com.vitormrock.finagent.domain;

import com.vitormrock.finagent.persistence.InMemoryBudgetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BudgetCalculatorServiceTest {

    private BudgetCalculatorService calculatorService;

    @BeforeEach
    void setUp() {
        calculatorService = new BudgetCalculatorService();
    }

    @Test
    @DisplayName("Cenário Oficial 11/26: deve calcular renda, subtotais, sobra livre (R$ 1.437,92), divisão 50/50 (R$ 718,96) e projeção (R$ 963,91)")
    void shouldCalculateOfficialNovember2026ScenarioAccurately() {
        MonthlyBudget officialBudget = InMemoryBudgetRepository.createOfficialNovember2026Budget();

        BudgetCalculationReport report = calculatorService.calculate(officialBudget);
        BudgetScenarioResult current = report.current();
        ProjectionSummary projection = report.projection();

        // Entradas consolidadas (5550.00 dinheiro + 500.00 VA = 6050.00)
        assertEquals(new BigDecimal("5550.00"), current.cashIncome());
        assertEquals(new BigDecimal("500.00"), current.foodVoucherIncome());
        assertEquals(new BigDecimal("6050.00"), current.totalIncome());

        // Subtotais por grupo de despesas
        assertEquals(
                new BigDecimal("3483.18"),
                current.subtotalsByGroup().get(ExpenseGroup.ESSENTIALS)
        );
        assertEquals(
                new BigDecimal("454.00"),
                current.subtotalsByGroup().get(ExpenseGroup.HEALTH_AND_ROUTINE)
        );
        assertEquals(
                new BigDecimal("674.90"),
                current.subtotalsByGroup().get(ExpenseGroup.SHOPPING_AND_INSTALLMENTS)
        );

        // Regra do VA no cenário 11/26 (500.00 VA cobre 100% de 500.00 Comida/Mercado)
        assertEquals(new BigDecimal("500.00"), current.foodVoucher().coveredByVoucher());
        assertEquals(new BigDecimal("0.00"), current.foodVoucher().paidFromCash());
        assertEquals(new BigDecimal("0.00"), current.foodVoucher().remainingVoucher());
        assertEquals(new BigDecimal("4112.08"), current.cashExpenses());

        // Despesas totais, sobra livre atual e divisão 50/50
        assertEquals(new BigDecimal("4612.08"), current.totalExpenses());
        assertEquals(new BigDecimal("1437.92"), current.freeBalance());
        assertEquals(new BigDecimal("1437.92"), current.freeCashBalance());
        assertEquals(new BigDecimal("718.96"), current.splitEach());
        assertEquals(new BigDecimal("718.96"), current.userShare());
        assertEquals(new BigDecimal("718.96"), current.motherShare());

        // Projeção sem as 3 parcelas (Stela 250.00 + Joia 149.90 + Boticário 90.00 = 489.90)
        assertEquals(new BigDecimal("489.90"), projection.excludedInstallmentsTotal());
        assertEquals(new BigDecimal("4122.18"), projection.projectedExpenses());
        assertEquals(new BigDecimal("1927.82"), projection.projectedFreeBalance());
        assertEquals(new BigDecimal("963.91"), projection.projectedSplitEach());
        assertEquals(new BigDecimal("963.91"), projection.projectedUserShare());
        assertEquals(new BigDecimal("963.91"), projection.projectedMotherShare());
        assertEquals(new BigDecimal("244.95"), projection.monthlyGainPerPerson());
    }

    @Test
    @DisplayName("Regra do VA: quando alimentação excede o VA, o excedente deve sair do caixa em dinheiro")
    void shouldDeductExcessFoodExpenseFromCashWhenExceedingFoodVoucher() {
        MonthlyBudget budget = new MonthlyBudget(
                YearMonth.of(2026, 11),
                List.of(
                        new IncomeEntry("i1", "Salário", Money.of("3000.00"), null, 1, IncomeType.CASH, PersonOwner.USER, true, ""),
                        new IncomeEntry("i2", "Vale Alimentação", Money.of("500.00"), null, null, IncomeType.FOOD_VOUCHER, PersonOwner.BENEFIT, true, "")
                ),
                List.of(
                        new ExpenseEntry("e1", "Mercado", Money.of("680.45"), ExpenseCategory.ALIMENTACAO, ExpenseScope.UNIFIED, false, true, false, ""),
                        new ExpenseEntry("e2", "Internet", Money.of("120.00"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, false, true, false, "")
                )
        );

        BudgetScenarioResult result = calculatorService.calculate(budget).current();

        assertEquals(new BigDecimal("3500.00"), result.totalIncome());
        assertEquals(new BigDecimal("800.45"), result.totalExpenses());
        assertEquals(new BigDecimal("500.00"), result.foodVoucher().coveredByVoucher());
        assertEquals(new BigDecimal("180.45"), result.foodVoucher().paidFromCash());
        assertEquals(new BigDecimal("0.00"), result.foodVoucher().remainingVoucher());
        assertEquals(new BigDecimal("300.45"), result.cashExpenses());
        assertEquals(new BigDecimal("2699.55"), result.freeCashBalance());
        assertEquals(new BigDecimal("2699.55"), result.freeBalance());
    }

    @Test
    @DisplayName("Regra do VA: quando alimentação é menor que o VA, nenhum centavo de alimentação sai do dinheiro")
    void shouldKeepRemainingVoucherAndZeroCashFoodExpenseWhenFoodIsLessThanVoucher() {
        MonthlyBudget budget = new MonthlyBudget(
                YearMonth.of(2026, 11),
                List.of(
                        new IncomeEntry("i1", "Salário", Money.of("2000.00"), null, 1, IncomeType.CASH, PersonOwner.USER, true, ""),
                        new IncomeEntry("i2", "Vale Alimentação", Money.of("500.00"), null, null, IncomeType.FOOD_VOUCHER, PersonOwner.BENEFIT, true, "")
                ),
                List.of(
                        new ExpenseEntry("e1", "Mercado", Money.of("350.00"), ExpenseCategory.ALIMENTACAO, ExpenseScope.UNIFIED, false, true, false, ""),
                        new ExpenseEntry("e2", "Luz", Money.of("250.00"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, false, true, false, "")
                )
        );

        BudgetScenarioResult result = calculatorService.calculate(budget).current();

        assertEquals(new BigDecimal("350.00"), result.foodVoucher().coveredByVoucher());
        assertEquals(new BigDecimal("0.00"), result.foodVoucher().paidFromCash());
        assertEquals(new BigDecimal("150.00"), result.foodVoucher().remainingVoucher());
        assertEquals(new BigDecimal("250.00"), result.cashExpenses());
        assertEquals(new BigDecimal("1750.00"), result.freeCashBalance());
        assertEquals(new BigDecimal("1900.00"), result.freeBalance());
    }

    @Test
    @DisplayName("Divisão 50/50: deve aplicar arredondamento HALF_UP em centavo ímpar e descontar despesas individuais apenas da metade correspondente")
    void shouldApplyHalfUpRoundingAndIndividualShareScope() {
        MonthlyBudget budget = new MonthlyBudget(
                YearMonth.of(2026, 11),
                List.of(
                        new IncomeEntry("i1", "Renda Unificada", Money.of("1000.00"), null, 1, IncomeType.CASH, PersonOwner.USER, true, "")
                ),
                List.of(
                        new ExpenseEntry("e1", "Conta Unificada", Money.of("899.99"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, false, true, false, ""),
                        new ExpenseEntry("e2", "Shampoo Individual", Money.of("10.00"), ExpenseCategory.COMPRAS_PARCELAMENTOS, ExpenseScope.USER_SHARE, false, true, false, ""),
                        new ExpenseEntry("e3", "Despesa Inativa", Money.of("500.00"), ExpenseCategory.COMPRAS_PARCELAMENTOS, ExpenseScope.UNIFIED, false, false, false, "")
                )
        );

        BudgetScenarioResult result = calculatorService.calculate(budget).current();

        // Sobra unificada = 1000.00 - 899.99 = 100.01 -> metade HALF_UP = 50.01
        assertEquals(new BigDecimal("909.99"), result.totalExpenses());
        assertEquals(new BigDecimal("90.01"), result.freeBalance());
        assertEquals(new BigDecimal("50.01"), result.splitEach());
        assertEquals(new BigDecimal("40.01"), result.userShare());
        assertEquals(new BigDecimal("50.01"), result.motherShare());
    }
}
