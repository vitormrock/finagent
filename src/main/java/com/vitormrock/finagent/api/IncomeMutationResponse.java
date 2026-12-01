package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.BudgetService;

/**
 * DTO retornado após atualizar uma entrada financeira, incluindo os totais e divisão 50/50 recalculados.
 */
public record IncomeMutationResponse(
        String yearMonth,
        BudgetResponse.IncomeItemDto income,
        BudgetResponse.TotalsDto totals,
        BudgetResponse.FoodVoucherDto foodVoucher,
        BudgetResponse.SplitDto split,
        BudgetResponse.ProjectionDto projection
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
                BudgetResponse.ProjectionDto.fromDomain(report.projection())
        );
    }
}
