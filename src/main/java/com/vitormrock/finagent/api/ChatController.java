package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialAdvisorService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

/**
 * Controller REST enxuto para interação com o Consultor Financeiro IA da família autenticada,
 * garantindo retorno sempre amigável sem expor erro 500 cru ao usuário.
 */
@RestController
@RequestMapping("/api/chat")
@Validated
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final FinancialAdvisorService advisorService;
    private final AuthenticatedUserProvider userProvider;

    public ChatController(FinancialAdvisorService advisorService, AuthenticatedUserProvider userProvider) {
        this.advisorService = advisorService;
        this.userProvider = userProvider;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        try {
            FinancialAdvisorService.AdvisorReply reply = advisorService.chat(
                    account,
                    request.yearMonth(),
                    request.message()
            );
            return ChatResponse.fromDomain(reply);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("Erro inesperado no endpoint /api/chat para o usuário '{}': {}",
                    account.username(), ex.getMessage(), ex);
            YearMonth fallbackPeriod = request.yearMonth() != null
                    ? request.yearMonth()
                    : BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
            return new ChatResponse(
                    fallbackPeriod.toString(),
                    FinancialAdvisorService.FRIENDLY_UNAVAILABLE_REPLY,
                    false,
                    List.of(),
                    false,
                    null,
                    List.of(),
                    false
            );
        }
    }
}
