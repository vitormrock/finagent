package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialAdvisorService;
import jakarta.validation.Valid;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller REST enxuto para interação com o Consultor Financeiro IA (Spring AI + Gemini).
 */
@RestController
@RequestMapping("/api/chat")
@Validated
public class ChatController {

    private final FinancialAdvisorService advisorService;

    public ChatController(FinancialAdvisorService advisorService) {
        this.advisorService = advisorService;
    }

    @PostMapping
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        FinancialAdvisorService.AdvisorReply reply = advisorService.chat(request.yearMonth(), request.message());
        return ChatResponse.fromDomain(reply);
    }
}
