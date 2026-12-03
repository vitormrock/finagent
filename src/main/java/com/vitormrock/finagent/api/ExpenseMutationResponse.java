package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.FamilyMember;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO retornado após criar ou atualizar uma despesa, incluindo saldos recalculados,
 * resumo individual por morador e estado Undo/Redo.
 */
public record ExpenseMutationResponse(
        String yearMonth,
        BudgetResponse.ExpenseItemDto expense,
        List<BudgetResponse.MemberShareDto> memberShares,
        BudgetResponse.TotalsDto totals,
        BudgetResponse.FoodVoucherDto foodVoucher,
        BudgetResponse.SplitDto split,
        BudgetResponse.ProjectionDto projection,
        BudgetResponse.HistoryDto history
) {
    public static ExpenseMutationResponse fromDomain(BudgetService.ExpenseMutationResult result) {
        BudgetCalculationReport report = result.overview().report();
        BudgetScenarioResult current = report.current();

        Map<String, String> memberNames = new LinkedHashMap<>();
        for (FamilyMember member : result.overview().members()) {
            memberNames.put(member.id(), member.name());
        }

        List<BudgetResponse.MemberShareDto> shareDtos = current.memberShares().stream()
                .map(BudgetResponse.MemberShareDto::fromDomain)
                .toList();

        return new ExpenseMutationResponse(
                result.overview().budget().yearMonth().toString(),
                BudgetResponse.ExpenseItemDto.fromDomain(result.expense(), memberNames),
                shareDtos,
                BudgetResponse.TotalsDto.fromDomain(current),
                BudgetResponse.FoodVoucherDto.fromDomain(current.foodVoucher()),
                BudgetResponse.SplitDto.fromDomain(current),
                BudgetResponse.ProjectionDto.fromDomain(report.projection()),
                BudgetResponse.HistoryDto.fromDomain(result.overview().history())
        );
    }
}
