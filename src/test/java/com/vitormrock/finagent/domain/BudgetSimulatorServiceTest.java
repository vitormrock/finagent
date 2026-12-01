package com.vitormrock.finagent.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BudgetSimulatorServiceTest {

    private BudgetSimulatorService simulatorService;

    @BeforeEach
    void setUp() {
        MonthlyBudget november2026 = BudgetScenarioFixtures.officialNovember2026Budget();
        BudgetRepository stubRepository = new BudgetRepository() {
            @Override
            public Optional<MonthlyBudget> findByYearMonth(YearMonth yearMonth) {
                return yearMonth.equals(november2026.yearMonth()) ? Optional.of(november2026) : Optional.empty();
            }

            @Override
            public Optional<PersistedExpense> findExpenseById(String id) {
                return Optional.empty();
            }

            @Override
            public Optional<PersistedIncome> findIncomeById(String id) {
                return Optional.empty();
            }

            @Override
            public ExpenseEntry createExpense(YearMonth yearMonth, ExpenseEntry expense) {
                throw new UnsupportedOperationException();
            }

            @Override
            public IncomeEntry createIncome(YearMonth yearMonth, IncomeEntry income) {
                throw new UnsupportedOperationException();
            }

            @Override
            public ExpenseEntry updateExpense(ExpenseEntry expense) {
                throw new UnsupportedOperationException();
            }

            @Override
            public IncomeEntry updateIncome(IncomeEntry income) {
                throw new UnsupportedOperationException();
            }

            @Override
            public YearMonth deleteExpense(String id) {
                throw new UnsupportedOperationException();
            }

            @Override
            public YearMonth deleteIncome(String id) {
                throw new UnsupportedOperationException();
            }
        };

        simulatorService = new BudgetSimulatorService(stubRepository, new BudgetCalculatorService());
    }

    @Test
    @DisplayName("Simulador de compra: deve classificar SAFE, CAUTION e DANGER corretamente sobre a metade individual")
    void shouldClassifyPurchaseSemaphoreAccurately() {
        PurchaseSimulationResult safe = simulatorService.simulatePurchase(
                YearMonth.of(2026, 11),
                "Shampoo para Vanessa",
                Money.of("65.00"),
                ExpenseScope.USER_SHARE
        );
        assertEquals(PurchaseSemaphore.SAFE, safe.semaphore());
        assertEquals(new BigDecimal("718.96"), safe.balanceBefore());
        assertEquals(new BigDecimal("653.96"), safe.balanceAfter());
        assertEquals(new BigDecimal("718.96"), safe.newMotherShare());

        PurchaseSimulationResult caution = simulatorService.simulatePurchase(
                YearMonth.of(2026, 11),
                "Tênis",
                Money.of("250.00"),
                ExpenseScope.USER_SHARE
        );
        assertEquals(PurchaseSemaphore.CAUTION, caution.semaphore());
        assertEquals(new BigDecimal("468.96"), caution.balanceAfter());

        PurchaseSimulationResult danger = simulatorService.simulatePurchase(
                YearMonth.of(2026, 11),
                "Celular à vista",
                Money.of("800.00"),
                ExpenseScope.USER_SHARE
        );
        assertEquals(PurchaseSemaphore.DANGER, danger.semaphore());
        assertEquals(new BigDecimal("-81.04"), danger.balanceAfter());
    }

    @Test
    @DisplayName("Simulador de salário: aumento para R$ 3.500,00 deve projetar R$ 2.837,92 de sobra e alocação 50/30/20 de R$ 350/210/140")
    void shouldSimulateSalaryIncreaseAndCalculate503020Allocation() {
        SalarySimulationResult result = simulatorService.simulateSalaryIncrease(
                YearMonth.of(2026, 11),
                Money.of("3500.00"),
                null,
                false,
                false
        );

        assertEquals(new BigDecimal("2100.00"), result.currentUserSalary());
        assertEquals(new BigDecimal("3500.00"), result.simulatedUserSalary());
        assertEquals(new BigDecimal("7450.00"), result.simulatedTotalIncome());
        assertEquals(new BigDecimal("2837.92"), result.simulatedFreeBalance());
        assertEquals(new BigDecimal("1418.96"), result.simulatedUserShare());
        assertEquals(new BigDecimal("1400.00"), result.totalExtraGain());
        assertEquals(new BigDecimal("700.00"), result.userExtraGain());

        assertEquals(new BigDecimal("350.00"), result.allocation503020().emergencyReserve50());
        assertEquals(new BigDecimal("4200.00"), result.allocation503020().emergencyReserveAnnual());
        assertEquals(new BigDecimal("210.00"), result.allocation503020().goalsAndInstallments30());
        assertEquals(new BigDecimal("140.00"), result.allocation503020().leisure20());
    }
}
