package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.BudgetService;

/**
 * DTO retornado após criar ou atualizar uma despesa, incluindo saldos recalculados e estado Undo/Redo.
 */
public record ExpenseMutationResponse(
        String yearMonth,
        BudgetResponse.ExpenseItemDto expense,
        BudgetResponse.TotalsDto totals,
        BudgetResponse.FoodVoucherDto foodVoucher,
        BudgetResponse.SplitDto split,
        BudgetResponse.ProjectionDto projection,
        BudgetResponse.HistoryDto history
) {
    public static ExpenseMutationResponse fromDomain(BudgetService.ExpenseMutationResult result) {
        BudgetCalculationReport report = result.overview().report();
        BudgetScenarioResult current = report.current();
        return new ExpenseMutationResponse(
                result.overview().budget().yearMonth().toString(),
                BudgetResponse.ExpenseItemDto.fromDomain(result.expense()),
                BudgetResponse.TotalsDto.fromDomain(current),
                BudgetResponse.FoodVoucherDto.fromDomain(current.foodVoucher()),
                BudgetResponse.SplitDto.fromDomain(current),
                BudgetResponse.ProjectionDto.fromDomain(report.projection()),
                BudgetResponse.HistoryDto.fromDomain(result.overview().history())
        );
    }
}
