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
 * Controller REST enxuto para criação, atualização parcial e remoção de entradas da família autenticada.
 */
@RestController
@RequestMapping("/api/incomes")
@Validated
public class IncomeController {

    private final BudgetService budgetService;
    private final AuthenticatedUserProvider userProvider;

    public IncomeController(BudgetService budgetService, AuthenticatedUserProvider userProvider) {
        this.budgetService = budgetService;
        this.userProvider = userProvider;
    }

    @PatchMapping("/{id}")
    public IncomeMutationResponse updateIncome(
            @PathVariable String id,
            @Valid @RequestBody UpdateIncomeRequest request
    ) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetService.IncomeMutationResult result = budgetService.updateIncome(
                account,
                id,
                request.amount(),
                request.received(),
                request.description(),
                request.note(),
                request.memberId(),
                request.memberId() != null,
                request.receiptDay()
        );
        return IncomeMutationResponse.fromDomain(result);
    }

    @PostMapping
    public ResponseEntity<IncomeMutationResponse> createIncome(@Valid @RequestBody CreateIncomeRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        YearMonth targetPeriod = request.yearMonth() != null
                ? request.yearMonth()
                : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;

        BudgetService.IncomeMutationResult result = budgetService.createIncome(
                account,
                targetPeriod,
                request.description(),
                request.amount(),
                request.type(),
                request.owner(),
                request.memberId(),
                request.receiptDay(),
                Boolean.TRUE.equals(request.received()),
                request.note()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(IncomeMutationResponse.fromDomain(result));
    }

    @DeleteMapping("/{id}")
    public BudgetResponse deleteIncome(@PathVariable String id) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetOverview overview = budgetService.deleteIncome(account, id);
        return BudgetResponse.fromDomain(overview);
    }
}
