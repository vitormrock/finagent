package com.vitormrock.finagent.domain;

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
        MonthlyBudget officialBudget = BudgetScenarioFixtures.officialNovember2026Budget();

        BudgetCalculationReport report = calculatorService.calculate(officialBudget);
        BudgetScenarioResult current = report.current();
        ProjectionSummary projection = report.projection();

        assertEquals(new BigDecimal("5550.00"), current.cashIncome());
        assertEquals(new BigDecimal("500.00"), current.foodVoucherIncome());
        assertEquals(new BigDecimal("6050.00"), current.totalIncome());

        assertEquals(new BigDecimal("3483.18"), current.subtotalsByGroup().get(ExpenseGroup.ESSENTIALS));
        assertEquals(new BigDecimal("454.00"), current.subtotalsByGroup().get(ExpenseGroup.HEALTH_AND_ROUTINE));
        assertEquals(new BigDecimal("674.90"), current.subtotalsByGroup().get(ExpenseGroup.SHOPPING_AND_INSTALLMENTS));

        assertEquals(new BigDecimal("500.00"), current.foodVoucher().coveredByVoucher());
        assertEquals(new BigDecimal("0.00"), current.foodVoucher().paidFromCash());
        assertEquals(new BigDecimal("0.00"), current.foodVoucher().remainingVoucher());
        assertEquals(new BigDecimal("4112.08"), current.cashExpenses());

        assertEquals(new BigDecimal("4612.08"), current.totalExpenses());
        assertEquals(new BigDecimal("1437.92"), current.freeBalance());
        assertEquals(new BigDecimal("1437.92"), current.freeCashBalance());
        assertEquals(new BigDecimal("718.96"), current.splitEach());
        assertEquals(new BigDecimal("718.96"), current.userShare());
        assertEquals(new BigDecimal("718.96"), current.motherShare());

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

        assertEquals(new BigDecimal("909.99"), result.totalExpenses());
        assertEquals(new BigDecimal("90.01"), result.freeBalance());
        assertEquals(new BigDecimal("50.01"), result.splitEach());
        assertEquals(new BigDecimal("40.01"), result.userShare());
        assertEquals(new BigDecimal("50.01"), result.motherShare());
    }

    @Test
    @DisplayName("Moradores dinâmicos (3 pessoas): deve calcular Caixa Único vs Só Contas da Casa exatamente em BigDecimal")
    void shouldCalculateBothSplitModesForDynamicThreeMemberHousehold() {
        List<FamilyMember> members = List.of(
                new FamilyMember("m-vitor", "Vitor", 1, true),
                new FamilyMember("m-leda", "Mãe Leda", 2, true),
                new FamilyMember("m-lucas", "Lucas", 3, true)
        );

        MonthlyBudget budget = new MonthlyBudget(
                YearMonth.of(2026, 12),
                List.of(
                        new IncomeEntry("i1", "Salário Vitor", Money.of("3600.00"), null, 1, IncomeType.CASH, PersonOwner.USER, "m-vitor", true, ""),
                        new IncomeEntry("i2", "Salário Mãe Leda", Money.of("2400.00"), null, 5, IncomeType.CASH, PersonOwner.MOTHER, "m-leda", true, ""),
                        new IncomeEntry("i3", "Salário Lucas", Money.of("1500.00"), null, 5, IncomeType.CASH, PersonOwner.USER, "m-lucas", true, "")
                ),
                List.of(
                        new ExpenseEntry("e1", "Aluguel", Money.of("2100.00"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, null, 10, true, false, true, false, ""),
                        new ExpenseEntry("e2", "Luz", Money.of("300.00"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, null, 5, true, false, true, false, ""),
                        new ExpenseEntry("e3", "Faculdade Vitor", Money.of("500.00"), ExpenseCategory.MORADIA_ESSENCIAIS, ExpenseScope.UNIFIED, "m-vitor", 15, true, false, true, false, ""),
                        new ExpenseEntry("e4", "Dentista Mãe Leda", Money.of("200.00"), ExpenseCategory.SAUDE_ROTINA, ExpenseScope.UNIFIED, "m-leda", 20, true, false, true, false, "")
                )
        );

        // 1) Caixa Único: soma 7500 - 3100 = 4400 / 3 = 1466.67 para cada morador
        BudgetScenarioResult caixaUnico = calculatorService
                .calculate(budget, members, SplitMode.CAIXA_UNICO)
                .current();
        assertEquals(new BigDecimal("7500.00"), caixaUnico.totalIncome());
        assertEquals(new BigDecimal("3100.00"), caixaUnico.totalExpenses());
        assertEquals(new BigDecimal("4400.00"), caixaUnico.freeBalance());
        assertEquals(3, caixaUnico.memberShares().size());
        assertEquals(new BigDecimal("1466.67"), caixaUnico.memberShares().get(0).remainingBalance());
        assertEquals(new BigDecimal("1466.67"), caixaUnico.memberShares().get(1).remainingBalance());
        assertEquals(new BigDecimal("1466.67"), caixaUnico.memberShares().get(2).remainingBalance());

        // 2) Só Contas da Casa: contas "Da Casa" = 2400 / 3 = 800 cada; contas individuais descontam só do dono
        BudgetScenarioResult soCasa = calculatorService
                .calculate(budget, members, SplitMode.SO_CONTAS_DA_CASA)
                .current();
        assertEquals(new BigDecimal("4400.00"), soCasa.freeBalance());
        assertEquals(new BigDecimal("800.00"), soCasa.memberShares().get(0).houseExpenseShare());
        assertEquals(new BigDecimal("500.00"), soCasa.memberShares().get(0).personalExpenses());
        assertEquals(new BigDecimal("2300.00"), soCasa.memberShares().get(0).remainingBalance()); // 3600 - 800 - 500
        assertEquals(new BigDecimal("1400.00"), soCasa.memberShares().get(1).remainingBalance()); // 2400 - 800 - 200
        assertEquals(new BigDecimal("700.00"), soCasa.memberShares().get(2).remainingBalance());  // 1500 - 800 - 0
    }
}
