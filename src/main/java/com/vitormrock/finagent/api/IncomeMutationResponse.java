package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.BudgetService;

/**
 * DTO retornado após criar ou atualizar uma entrada financeira, incluindo saldos recalculados e estado Undo/Redo.
 */
public record IncomeMutationResponse(
        String yearMonth,
        BudgetResponse.IncomeItemDto income,
        BudgetResponse.TotalsDto totals,
        BudgetResponse.FoodVoucherDto foodVoucher,
        BudgetResponse.SplitDto split,
        BudgetResponse.ProjectionDto projection,
        BudgetResponse.HistoryDto history
) {
    public static IncomeMutationResponse fromDomain(BudgetService.IncomeMutationResult result) {
        BudgetCalculationReport report = result.overview().report();
        BudgetScenarioResult current = report.current();
        return new IncomeMutationResponse(
                result.overview().budget().yearMonth().toString(),
                BudgetResponse.IncomeItemDto.fromDomain(result.income()),
                BudgetResponse.TotalsDto.fromDomain(current),
                BudgetResponse.FoodVoucherDto.fromDomain(current.foodVoucher()),
                BudgetResponse.SplitDto.fromDomain(current),
                BudgetResponse.ProjectionDto.fromDomain(report.projection()),
                BudgetResponse.HistoryDto.fromDomain(result.overview().history())
        );
    }
}
