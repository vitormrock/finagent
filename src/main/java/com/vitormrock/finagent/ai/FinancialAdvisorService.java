package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serviço do Consultor IA com cache isolado por usuário/família e invalidação automática
 * sempre que receitas ou despesas da família mudam.
 */
@Service
public class FinancialAdvisorService {

    public record AdvisorReply(
            YearMonth yearMonth,
            String reply,
            boolean budgetMutated,
            List<String> executedTools,
            boolean cached
    ) {
    }

    private final ChatClient chatClient;
    private final ToolExecutionTracker executionTracker;
    private final AdvisorResponseCache responseCache;
    private final String configuredApiKey;

    public FinancialAdvisorService(
            ChatClient financialChatClient,
            ToolExecutionTracker executionTracker,
            AdvisorResponseCache responseCache,
            @Value("${spring.ai.google.genai.api-key:UNSET}") String configuredApiKey
    ) {
        this.chatClient = Objects.requireNonNull(financialChatClient);
        this.executionTracker = Objects.requireNonNull(executionTracker);
        this.responseCache = Objects.requireNonNull(responseCache);
        this.configuredApiKey = configuredApiKey;
    }

    public AdvisorReply chat(FamilyAccount account, YearMonth yearMonth, String userMessage) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        if (userMessage == null || userMessage.isBlank()) {
            throw new IllegalArgumentException("Escreva sua dúvida antes de enviar.");
        }
        if (configuredApiKey == null || configuredApiKey.isBlank() || "UNSET".equals(configuredApiKey.trim())) {
            throw new AiConfigurationException(
                    "Variável de ambiente GEMINI_API_KEY não configurada. Exporte GEMINI_API_KEY para ativar a conversa com a IA."
            );
        }

        YearMonth targetPeriod = yearMonth != null ? yearMonth : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        String trimmedMessage = userMessage.trim();

        // Verifica o cache de respostas da família antes de acionar a API externa
        Optional<AdvisorResponseCache.CachedAdvisorEntry> cached = responseCache.find(
                account.id(),
                targetPeriod,
                trimmedMessage
        );
        if (cached.isPresent()) {
            AdvisorResponseCache.CachedAdvisorEntry hit = cached.get();
            return new AdvisorReply(targetPeriod, hit.reply(), false, hit.executedTools(), true);
        }

        String contextualizedPrompt = "[Mês: " + targetPeriod
                + " | Família: " + account.displayName() + " + " + account.partnerName() + "]\n"
                + "Mensagem: " + trimmedMessage;

        executionTracker.startTurn(account);
        try {
            String content = chatClient.prompt()
                    .user(contextualizedPrompt)
                    .call()
                    .content();

            ToolExecutionTracker.TurnSnapshot snapshot = executionTracker.finishTurn();
            String safeContent = (content == null || content.isBlank())
                    ? "Pronto! Atualização concluída."
                    : content.trim();

            // Armazena no cache apenas consultas que não realizaram mutação no orçamento
            if (!snapshot.budgetMutated()) {
                responseCache.put(
                        account.id(),
                        targetPeriod,
                        trimmedMessage,
                        safeContent,
                        snapshot.executedTools()
                );
            }

            return new AdvisorReply(
                    targetPeriod,
                    safeContent,
                    snapshot.budgetMutated(),
                    snapshot.executedTools(),
                    false
            );
        } catch (RuntimeException ex) {
            executionTracker.finishTurn();
            throw ex;
        }
    }
}
