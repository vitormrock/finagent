package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST enxuto para atualização parcial de entradas financeiras.
 */
@RestController
@RequestMapping("/api/incomes")
@Validated
public class IncomeController {

    private final BudgetService budgetService;

    public IncomeController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @PatchMapping("/{id}")
    public IncomeMutationResponse updateIncome(
            @PathVariable String id,
            @Valid @RequestBody UpdateIncomeRequest request
    ) {
        BudgetService.IncomeMutationResult result = budgetService.updateIncome(
                id,
                request.amount(),
                request.received(),
                request.description(),
                request.note()
        );
        return IncomeMutationResponse.fromDomain(result);
    }
}
