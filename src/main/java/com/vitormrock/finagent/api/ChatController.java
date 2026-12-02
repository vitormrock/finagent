package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialAdvisorService;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST enxuto para interação com o Consultor Financeiro IA da família autenticada.
 */
@RestController
@RequestMapping("/api/chat")
@Validated
public class ChatController {

    private final FinancialAdvisorService advisorService;
    private final AuthenticatedUserProvider userProvider;

    public ChatController(FinancialAdvisorService advisorService, AuthenticatedUserProvider userProvider) {
        this.advisorService = advisorService;
        this.userProvider = userProvider;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        FamilyAccount account = userProvider.getAuthenticatedAccount();
        FinancialAdvisorService.AdvisorReply reply = advisorService.chat(
                account,
                request.yearMonth(),
                request.message()
        );
        return ChatResponse.fromDomain(reply);
    }
}
