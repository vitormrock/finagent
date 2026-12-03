package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialAdvisorService;

import java.util.List;

/**
 * DTO de resposta do Consultor Financeiro IA, informando mutações de @Tool, uso de cache,
 * disponibilidade do modelo e sinalização de navegação automática após lançamento em lote.
 */
public record ChatResponse(
        String yearMonth,
        String reply,
        boolean budgetMutated,
        List<String> executedTools,
        boolean cached,
        String navigateTo,
        List<String> createdItems,
        boolean available
) {
    public static ChatResponse fromDomain(FinancialAdvisorService.AdvisorReply advisorReply) {
        return new ChatResponse(
                advisorReply.yearMonth().toString(),
                advisorReply.reply(),
                advisorReply.budgetMutated(),
                advisorReply.executedTools(),
                advisorReply.cached(),
                advisorReply.navigateTo(),
                advisorReply.createdItems() != null ? List.copyOf(advisorReply.createdItems()) : List.of(),
                advisorReply.available()
        );
    }
}
