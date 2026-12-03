package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetService;

import java.util.List;

/**
 * DTO retornado pela @Tool em lote (registerBatchItems) com o resumo dos itens criados
 * e o orçamento recalculado da casa.
 */
public record BatchRegistrationResponse(
        String yearMonth,
        int createdIncomesCount,
        int createdExpensesCount,
        List<String> createdItemsSummary,
        BudgetResponse budget
) {
    public static BatchRegistrationResponse fromDomain(BudgetService.BatchRegistrationResult result) {
        return new BatchRegistrationResponse(
                result.yearMonth().toString(),
                result.createdIncomes().size(),
                result.createdExpenses().size(),
                result.createdItemsSummary(),
                BudgetResponse.fromDomain(result.overview())
        );
    }
}
