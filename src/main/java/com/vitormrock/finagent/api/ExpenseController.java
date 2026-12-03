package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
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
 * Controller REST enxuto para criação, atualização parcial e remoção de despesas da família autenticada.
 */
@RestController
@RequestMapping("/api/expenses")
@Validated
public class ExpenseController {

    private final BudgetService budgetService;
    private final AuthenticatedUserProvider userProvider;

    public ExpenseController(BudgetService budgetService, AuthenticatedUserProvider userProvider) {
        this.budgetService = budgetService;
        this.userProvider = userProvider;
    }

    @PatchMapping("/{id}")
    public ExpenseMutationResponse updateExpense(
            @PathVariable String id,
            @Valid @RequestBody UpdateExpenseRequest request
    ) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetService.ExpenseMutationResult result = budgetService.updateExpense(
                account,
                id,
                request.amount(),
                request.paid(),
                request.description(),
                request.note(),
                request.excludeInProjection(),
                request.memberId(),
                request.memberId() != null,
                request.dueDay(),
                request.recurring()
        );
        return ExpenseMutationResponse.fromDomain(result);
    }

    @PostMapping
    public ResponseEntity<ExpenseMutationResponse> createExpense(@Valid @RequestBody CreateExpenseRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        YearMonth targetPeriod = request.yearMonth() != null
                ? request.yearMonth()
                : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;

        BudgetService.ExpenseMutationResult result = budgetService.createExpense(
                account,
                targetPeriod,
                request.description(),
                request.amount(),
                request.category(),
                request.scope(),
                request.memberId(),
                request.dueDay(),
                request.recurring(),
                Boolean.TRUE.equals(request.paid()),
                Boolean.TRUE.equals(request.excludeInProjection()),
                request.note()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ExpenseMutationResponse.fromDomain(result));
    }

    @DeleteMapping("/{id}")
    public BudgetResponse deleteExpense(@PathVariable String id) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetOverview overview = budgetService.deleteExpense(account, id);
        return BudgetResponse.fromDomain(overview);
    }
}
