package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * Controller REST enxuto para operações de Desfazer (undo) e Refazer (redo)
 * respaldadas pela Lista Duplamente Encadeada da sessão do usuário.
 */
@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final BudgetService budgetService;
    private final AuthenticatedUserProvider userProvider;

    public HistoryController(BudgetService budgetService, AuthenticatedUserProvider userProvider) {
        this.budgetService = budgetService;
        this.userProvider = userProvider;
    }

    @PostMapping("/undo")
    public BudgetResponse undo(@RequestParam(required = false) YearMonth yearMonth) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetOverview overview = budgetService.undoLastAction(account, yearMonth);
        return BudgetResponse.fromDomain(overview);
    }

    @PostMapping("/redo")
    public BudgetResponse redo(@RequestParam(required = false) YearMonth yearMonth) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        BudgetOverview overview = budgetService.redoLastAction(account, yearMonth);
        return BudgetResponse.fromDomain(overview);
    }
}
