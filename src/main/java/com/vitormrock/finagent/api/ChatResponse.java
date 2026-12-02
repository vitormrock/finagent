package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialAdvisorService;

import java.util.List;

/**
 * DTO de resposta do Consultor Financeiro IA, informando se o agente alterou alguma conta via @Tool.
 */
public record ChatResponse(
        String yearMonth,
        String reply,
        boolean budgetMutated,
        List<String> executedTools
) {
    public static ChatResponse fromDomain(FinancialAdvisorService.AdvisorReply advisorReply) {
        return new ChatResponse(
                advisorReply.yearMonth().toString(),
                advisorReply.reply(),
                advisorReply.budgetMutated(),
                advisorReply.executedTools()
        );
    }
}
