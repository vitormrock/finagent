package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.AdvisorResponseCache;
import com.vitormrock.finagent.ai.FinancialTools;
import com.vitormrock.finagent.domain.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "cenario_11_26")
@Transactional
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FinancialTools financialTools;

    @Autowired
    private AdvisorResponseCache advisorResponseCache;

    @MockitoBean(name = "financialChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient financialChatClient;

    @BeforeEach
    void clearCache() {
        advisorResponseCache.invalidateUser("user-cenario-11-26");
    }

    @Test
    @DisplayName("POST /api/chat deve retornar budgetMutated=true quando o agente invocar @Tool de atualização de conta")
    void shouldReturnMutatedTrueWhenAgentUpdatesExpenseViaTool() throws Exception {
        when(financialChatClient.prompt().user(anyString()).call().content()).thenAnswer(invocation -> {
            financialTools.updateExpense("Luz", Money.of("268.50"), true, null, "2026-11");
            return "Atualizei a conta de **Luz** para **R$ 268,50**! Agora sobram **R$ 734,71** para cada um.";
        });

        String payload = """
                {
                  "yearMonth": "2026-11",
                  "message": "A luz veio R$ 268,50 e já paguei, atualiza por favor"
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.budgetMutated").value(true))
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.executedTools", contains("updateExpense")))
                .andExpect(jsonPath("$.reply").value("Atualizei a conta de **Luz** para **R$ 268,50**! Agora sobram **R$ 734,71** para cada um."));

        mockMvc.perform(get("/api/budget/2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(1469.42))
                .andExpect(jsonPath("$.split.userShare").value(734.71));
    }

    @Test
    @DisplayName("Cache da IA: deve reutilizar resposta em consulta repetida e invalidar automaticamente ao alterar conta")
    void shouldCacheRepeatedConsultationAndInvalidateAutomaticallyOnMutation() throws Exception {
        AtomicInteger aiCalls = new AtomicInteger(0);
        when(financialChatClient.prompt().user(anyString()).call().content()).thenAnswer(invocation -> {
            int count = aiCalls.incrementAndGet();
            financialTools.getBudgetSummary("2026-11");
            return "Consulta #" + count + ": sobra livre verificada.";
        });

        // 1ª chamada vai ao modelo (cached = false)
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"Quanto sobra pra cada um hoje?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.reply").value("Consulta #1: sobra livre verificada."));
        assertEquals(1, aiCalls.get());

        // 2ª chamada igual (com variação de espaços/maiúsculas) vem do cache sem chamar o modelo
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"  quanto sobra pra cada um hoje?  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(true))
                .andExpect(jsonPath("$.reply").value("Consulta #1: sobra livre verificada."));
        assertEquals(1, aiCalls.get());

        // Mutação na conta de Luz invalida automaticamente o cache deste usuário
        mockMvc.perform(patch("/api/expenses/exp-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 250.00}"))
                .andExpect(status().isOk());

        // 3ª chamada vai novamente ao modelo com os dados atualizados
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"Quanto sobra pra cada um hoje?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.reply").value("Consulta #2: sobra livre verificada."));
        assertEquals(2, aiCalls.get());
    }

    @Test
    @DisplayName("POST /api/chat deve retornar 400 Bad Request para mensagem em branco")
    void shouldReturn400WhenChatMessageIsBlank() throws Exception {
        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
