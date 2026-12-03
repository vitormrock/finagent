package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Serviço do Consultor IA com cache isolado por usuário/família, reconhecimento dinâmico de
 * moradores/modo de divisão e fallback acolhedor em caso de falha na API do Gemini.
 */
@Service
public class FinancialAdvisorService {

    private static final Logger log = LoggerFactory.getLogger(FinancialAdvisorService.class);

    public static final String FRIENDLY_UNAVAILABLE_REPLY =
            "Nosso Ajudante de IA está indisponível no momento para responder por aqui, mas fique tranquilo: "
                    + "todas as suas contas, entradas e divisões da casa continuam funcionando normalmente! "
                    + "Você pode lançar ou ajustar seus valores direto na tela Nossa Casa e tentar conversar novamente daqui a pouco.";

    public record AdvisorReply(
            YearMonth yearMonth,
            String reply,
            boolean budgetMutated,
            List<String> executedTools,
            boolean cached,
            String navigateTo,
            List<String> createdItems,
            boolean available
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
            throw new IllegalArgumentException("Escreva sua mensagem antes de enviar.");
        }

        YearMonth targetPeriod = yearMonth != null ? yearMonth : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        String trimmedMessage = userMessage.trim();

        if (configuredApiKey == null || configuredApiKey.isBlank() || "UNSET".equals(configuredApiKey.trim())) {
            log.warn("Ajudante IA indisponível para '{}': variável de ambiente GEMINI_API_KEY não configurada.",
                    account.username());
            return new AdvisorReply(
                    targetPeriod,
                    FRIENDLY_UNAVAILABLE_REPLY,
                    false,
                    List.of(),
                    false,
                    null,
                    List.of(),
                    false
            );
        }

        // Verifica o cache de respostas da família antes de acionar a API externa
        Optional<AdvisorResponseCache.CachedAdvisorEntry> cached = responseCache.find(
                account.id(),
                targetPeriod,
                trimmedMessage
        );
        if (cached.isPresent()) {
            AdvisorResponseCache.CachedAdvisorEntry hit = cached.get();
            return new AdvisorReply(
                    targetPeriod,
                    hit.reply(),
                    false,
                    hit.executedTools(),
                    true,
                    null,
                    List.of(),
                    true
            );
        }

        String contextualizedPrompt = "[Mês: " + targetPeriod
                + " | Moradores da Casa: " + account.memberNamesJoined()
                + " (além da opção compartilhada 'Da Casa')"
                + " | Modo de Divisão Ativo: " + account.splitMode().getLabel()
                + " (" + account.splitMode().name() + ")]\n"
                + "Mensagem: " + trimmedMessage;

        executionTracker.startTurn(account);
        try {
            String content = chatClient.prompt()
                    .user(contextualizedPrompt)
                    .call()
                    .content();

            ToolExecutionTracker.TurnSnapshot snapshot = executionTracker.finishTurn();
            String safeContent = (content == null || content.isBlank())
                    ? "Pronto! Tudo organizado na sua Casa em Dia."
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
                    false,
                    snapshot.navigateTo(),
                    snapshot.createdItems(),
                    true
            );
        } catch (Exception ex) {
            ToolExecutionTracker.TurnSnapshot snapshot = executionTracker.finishTurn();
            log.error("Falha técnica ao consultar a API do Gemini para o usuário '{}' no período {}: {}",
                    account.username(), targetPeriod, ex.getMessage(), ex);
            return new AdvisorReply(
                    targetPeriod,
                    FRIENDLY_UNAVAILABLE_REPLY,
                    snapshot.budgetMutated(),
                    snapshot.executedTools(),
                    false,
                    snapshot.navigateTo(),
                    snapshot.createdItems(),
                    false
            );
        }
    }
}
