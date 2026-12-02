package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.BudgetSimulatorService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Serviço de aplicação do Consultor Financeiro IA, gerenciando validação de configuração,
 * invocação do ChatClient e detecção de mutações executadas via Tool Calling.
 */
@Service
public class FinancialAdvisorService {

    public record AdvisorReply(
            YearMonth yearMonth,
            String reply,
            boolean budgetMutated,
            List<String> executedTools
    ) {
    }

    private final ChatClient chatClient;
    private final ToolExecutionTracker executionTracker;
    private final String configuredApiKey;

    public FinancialAdvisorService(
            ChatClient financialChatClient,
            ToolExecutionTracker executionTracker,
            @Value("${spring.ai.google.genai.api-key:UNSET}") String configuredApiKey
    ) {
        this.chatClient = Objects.requireNonNull(financialChatClient);
        this.executionTracker = Objects.requireNonNull(executionTracker);
        this.configuredApiKey = configuredApiKey;
    }

    public AdvisorReply chat(YearMonth yearMonth, String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            throw new IllegalArgumentException("A mensagem enviada ao Consultor IA não pode ser vazia");
        }
        if (configuredApiKey == null || configuredApiKey.isBlank() || "UNSET".equals(configuredApiKey.trim())) {
            throw new AiConfigurationException(
                    "Variável de ambiente GEMINI_API_KEY não configurada. Exporte GEMINI_API_KEY antes de iniciar o FinAgent para usar o Consultor IA."
            );
        }

        YearMonth targetPeriod = yearMonth != null ? yearMonth : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        String contextualizedPrompt = "[Período de referência: " + targetPeriod + "]\nPergunta do usuário: " + userMessage.trim();

        executionTracker.startTurn();
        try {
            String content = chatClient.prompt()
                    .user(contextualizedPrompt)
                    .call()
                    .content();

            ToolExecutionTracker.TurnSnapshot snapshot = executionTracker.finishTurn();
            String safeContent = (content == null || content.isBlank())
                    ? "Operação processada com sucesso."
                    : content.trim();

            return new AdvisorReply(
                    targetPeriod,
                    safeContent,
                    snapshot.budgetMutated(),
                    snapshot.executedTools()
            );
        } catch (RuntimeException ex) {
            executionTracker.finishTurn();
            throw ex;
        }
    }
}
