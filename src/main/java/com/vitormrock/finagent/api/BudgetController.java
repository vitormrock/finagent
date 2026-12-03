package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.MonthComparisonReport;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * Controller REST enxuto para exposição do orçamento mensal, cópia de contas fixas do mês
 * anterior e comparativo entre meses da família autenticada.
 */
@RestController
@RequestMapping("/api/budget")
@Validated
public class BudgetController {

    private final BudgetService budgetService;
    private final AuthenticatedUserProvider userProvider;

    public BudgetController(BudgetService budgetService, AuthenticatedUserProvider userProvider) {
        this.budgetService = budgetService;
        this.userProvider = userProvider;
    }

    @GetMapping("/comparison")
    public MonthComparisonResponse compareMonths() {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        MonthComparisonReport report = budgetService.compareMonths(account);
        return MonthComparisonResponse.fromDomain(report);
    }

    @GetMapping("/{yearMonth}")
    public BudgetResponse getBudget(@PathVariable YearMonth yearMonth) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetOverview overview = budgetService.getBudgetOverview(account, yearMonth);
        return BudgetResponse.fromDomain(overview);
    }

    @PostMapping("/{yearMonth}/copy-previous-fixed")
    public CopyFixedExpensesResponse copyPreviousFixedExpenses(@PathVariable YearMonth yearMonth) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetService.CopyFixedExpensesResult result =
                budgetService.copyFixedExpensesFromPreviousMonth(account, yearMonth);
        return CopyFixedExpensesResponse.fromDomain(result);
    }
}
