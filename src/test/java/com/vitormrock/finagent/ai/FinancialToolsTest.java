package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.api.BudgetResponse;
import com.vitormrock.finagent.api.ExpenseMutationResponse;
import com.vitormrock.finagent.api.PurchaseSimulationResponse;
import com.vitormrock.finagent.api.SalarySimulationResponse;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.Money;
import com.vitormrock.finagent.domain.PurchaseSemaphore;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@WithMockUser(username = "cenario_11_26")
@Transactional
class FinancialToolsTest {

    @Autowired
    private FinancialTools financialTools;

    @Autowired
    private ToolExecutionTracker executionTracker;

    @Test
    @DisplayName("@Tool getBudgetSummary: deve consultar saldo e divisão 50/50 sem marcar mutação")
    void shouldGetBudgetSummaryWithoutMarkingMutation() {
        executionTracker.startTurn();

        BudgetResponse summary = financialTools.getBudgetSummary("2026-11");
        ToolExecutionTracker.TurnSnapshot turn = executionTracker.finishTurn();

        assertEquals("2026-11", summary.yearMonth());
        assertEquals(new BigDecimal("1437.92"), summary.totals().freeBalance());
        assertEquals(new BigDecimal("718.96"), summary.split().userShare());
        assertFalse(turn.budgetMutated());
        assertEquals(List.of("getBudgetSummary"), turn.executedTools());
    }

    @Test
    @DisplayName("@Tool updateExpense: deve localizar conta pelo nome ('Luz'), atualizar valor/status e marcar mutação")
    void shouldUpdateExpenseByNameAndMarkBudgetMutated() {
        executionTracker.startTurn();

        ExpenseMutationResponse response = financialTools.updateExpense(
                "Luz",
                Money.of("268.50"),
                true,
                null,
                "2026-11"
        );
        ToolExecutionTracker.TurnSnapshot turn = executionTracker.finishTurn();

        assertEquals("exp-3", response.expense().id());
        assertEquals(new BigDecimal("268.50"), response.expense().amount());
        assertTrue(response.expense().paid());
        assertEquals(new BigDecimal("1469.42"), response.totals().freeBalance());
        assertEquals(new BigDecimal("734.71"), response.split().userShare());
        assertTrue(turn.budgetMutated());
        assertEquals(List.of("updateExpense"), turn.executedTools());
    }

    @Test
    @DisplayName("@Tool createExpense: deve lançar nova despesa na metade individual e marcar mutação")
    void shouldCreateExpenseAndMarkBudgetMutated() {
        executionTracker.startTurn();

        ExpenseMutationResponse response = financialTools.createExpense(
                "Shampoo para Vanessa",
                Money.of("65.00"),
                ExpenseCategory.COMPRAS_PARCELAMENTOS,
                ExpenseScope.USER_SHARE,
                "Via IA",
                "2026-11"
        );
        ToolExecutionTracker.TurnSnapshot turn = executionTracker.finishTurn();

        assertEquals(new BigDecimal("653.96"), response.split().userShare());
        assertEquals(new BigDecimal("718.96"), response.split().motherShare());
        assertTrue(turn.budgetMutated());
        assertEquals(List.of("createExpense"), turn.executedTools());
    }

    @Test
    @DisplayName("@Tool simulatePurchase e simulateSalaryIncrease: devem simular cenários sem alterar banco")
    void shouldSimulatePurchaseAndSalaryWithoutMutatingBudget() {
        executionTracker.startTurn();

        PurchaseSimulationResponse purchase = financialTools.simulatePurchase(
                "Shampoo",
                Money.of("65.00"),
                ExpenseScope.USER_SHARE,
                "2026-11"
        );
        SalarySimulationResponse salary = financialTools.simulateSalaryIncrease(
                Money.of("3500.00"),
                null,
                false,
                false,
                "2026-11"
        );
        ToolExecutionTracker.TurnSnapshot turn = executionTracker.finishTurn();

        assertEquals(PurchaseSemaphore.SAFE, purchase.semaphore());
        assertEquals(new BigDecimal("653.96"), purchase.balanceAfter());
        assertEquals(new BigDecimal("2837.92"), salary.simulatedFreeBalance());
        assertEquals(new BigDecimal("350.00"), salary.allocation503020().emergencyReserve50());
        assertFalse(turn.budgetMutated());
        assertEquals(List.of("simulatePurchase", "simulateSalaryIncrease"), turn.executedTools());
    }
}
