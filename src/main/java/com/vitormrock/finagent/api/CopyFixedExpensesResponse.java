package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetService;

/**
 * DTO retornado ao copiar as contas fixas do mês anterior desmarcadas como não pagas.
 */
public record CopyFixedExpensesResponse(
        String sourceYearMonth,
        String targetYearMonth,
        int copiedCount,
        BudgetResponse budget
) {
    public static CopyFixedExpensesResponse fromDomain(BudgetService.CopyFixedExpensesResult result) {
        return new CopyFixedExpensesResponse(
                result.sourceYearMonth().toString(),
                result.targetYearMonth().toString(),
                result.copiedCount(),
                BudgetResponse.fromDomain(result.overview())
        );
    }
}
