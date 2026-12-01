package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

/**
 * Controller REST enxuto para exposição do orçamento consolidado por período (YYYY-MM).
 */
@RestController
@RequestMapping("/api/budget")
@Validated
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping("/{yearMonth}")
    public BudgetResponse getBudget(@PathVariable YearMonth yearMonth) {
        BudgetOverview overview = budgetService.getBudgetOverview(yearMonth);
        return BudgetResponse.fromDomain(overview);
    }
}
