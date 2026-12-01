package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * Controller REST enxuto para criação, atualização parcial e remoção de despesas.
 */
@RestController
@RequestMapping("/api/expenses")
@Validated
public class ExpenseController {

    private final BudgetService budgetService;

    public ExpenseController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @PatchMapping("/{id}")
    public ExpenseMutationResponse updateExpense(
            @PathVariable String id,
            @Valid @RequestBody UpdateExpenseRequest request
    ) {
        BudgetService.ExpenseMutationResult result = budgetService.updateExpense(
                id,
                request.amount(),
                request.paid(),
                request.description(),
                request.note(),
                request.excludeInProjection()
        );
        return ExpenseMutationResponse.fromDomain(result);
    }

    @PostMapping
    public ResponseEntity<ExpenseMutationResponse> createExpense(@Valid @RequestBody CreateExpenseRequest request) {
        YearMonth targetPeriod = request.yearMonth() != null
                ? request.yearMonth()
                : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;

        BudgetService.ExpenseMutationResult result = budgetService.createExpense(
                targetPeriod,
                request.description(),
                request.amount(),
                request.category(),
                request.scope(),
                Boolean.TRUE.equals(request.paid()),
                Boolean.TRUE.equals(request.excludeInProjection()),
                request.note()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ExpenseMutationResponse.fromDomain(result));
    }

    @DeleteMapping("/{id}")
    public BudgetResponse deleteExpense(@PathVariable String id) {
        BudgetOverview overview = budgetService.deleteExpense(id);
        return BudgetResponse.fromDomain(overview);
    }
}
