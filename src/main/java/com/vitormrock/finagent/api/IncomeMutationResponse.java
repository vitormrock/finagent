package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.FamilyMember;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO retornado após criar ou atualizar uma entrada financeira, incluindo saldos recalculados,
 * resumo individual por morador e estado Undo/Redo.
 */
public record IncomeMutationResponse(
        String yearMonth,
        BudgetResponse.IncomeItemDto income,
        List<BudgetResponse.MemberShareDto> memberShares,
        BudgetResponse.TotalsDto totals,
        BudgetResponse.FoodVoucherDto foodVoucher,
        BudgetResponse.SplitDto split,
        BudgetResponse.ProjectionDto projection,
        BudgetResponse.HistoryDto history
) {
    public static IncomeMutationResponse fromDomain(BudgetService.IncomeMutationResult result) {
        BudgetCalculationReport report = result.overview().report();
        BudgetScenarioResult current = report.current();

        Map<String, String> memberNames = new LinkedHashMap<>();
        for (FamilyMember member : result.overview().members()) {
            memberNames.put(member.id(), member.name());
        }

        List<BudgetResponse.MemberShareDto> shareDtos = current.memberShares().stream()
                .map(BudgetResponse.MemberShareDto::fromDomain)
                .toList();

        return new IncomeMutationResponse(
                result.overview().budget().yearMonth().toString(),
                BudgetResponse.IncomeItemDto.fromDomain(result.income(), memberNames),
                shareDtos,
                BudgetResponse.TotalsDto.fromDomain(current),
                BudgetResponse.FoodVoucherDto.fromDomain(current.foodVoucher()),
                BudgetResponse.SplitDto.fromDomain(current),
                BudgetResponse.ProjectionDto.fromDomain(report.projection()),
                BudgetResponse.HistoryDto.fromDomain(result.overview().history())
        );
    }
}
