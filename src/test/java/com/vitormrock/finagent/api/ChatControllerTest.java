package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.AdvisorResponseCache;
import com.vitormrock.finagent.ai.FinancialTools;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.Money;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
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

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.executedTools", contains("updateExpense")))
                .andExpect(jsonPath("$.reply").value("Atualizei a conta de **Luz** para **R$ 268,50**! Agora sobram **R$ 734,71** para cada um."));

        mockMvc.perform(get("/api/budget/2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(1469.42))
                .andExpect(jsonPath("$.split.userShare").value(734.71));
    }

    @Test
    @DisplayName("Lançamento em Lote pela IA: deve gravar entradas e contas, retornar navigateTo='casa', invalidar cache e suportar Undo/Redo")
    void shouldRegisterBatchItemsNavigateToCasaAndSupportUndoRedo() throws Exception {
        when(financialChatClient.prompt().user(anyString()).call().content()).thenAnswer(invocation -> {
            financialTools.registerBatchItems(
                    List.of(
                            new FinancialTools.BatchIncomeItem("Meu Salário", Money.of("2100.00"), "Meu", IncomeType.CASH, 1, false),
                            new FinancialTools.BatchIncomeItem("Salário da Mãe", Money.of("2000.00"), "Mãe", IncomeType.CASH, 5, false)
                    ),
                    List.of(
                            new FinancialTools.BatchExpenseItem("Aluguel", Money.of("2300.00"), "Da Casa", 15, ExpenseCategory.MORADIA_ESSENCIAIS, true, false),
                            new FinancialTools.BatchExpenseItem("Luz", Money.of("300.00"), "Da Casa", 10, ExpenseCategory.MORADIA_ESSENCIAIS, true, false),
                            new FinancialTools.BatchExpenseItem("Dentista da Mãe", Money.of("140.00"), "Mãe", null, ExpenseCategory.SAUDE_ROTINA, false, false)
                    ),
                    "2026-12"
            );
            return "Prontinho! Lancei as 2 entradas e as 3 contas de dezembro para vocês.";
        });

        String payload = """
                {
                  "yearMonth": "2026-12",
                  "message": "Meu salário é 2100, da mãe é 2000. Aluguel 2300 dia 15, luz 300 dia 10, dentista da mãe 140"
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.budgetMutated").value(true))
                .andExpect(jsonPath("$.navigateTo").value("casa"))
                .andExpect(jsonPath("$.executedTools", contains("registerBatchItems")))
                .andExpect(jsonPath("$.createdItems", hasSize(5)))
                .andExpect(jsonPath("$.createdItems[3]", containsString("vence dia 10")));

        // Verifica que 2026-12 tem as 2 entradas e 3 contas ordenadas pelo dia de vencimento (Luz dia 10 primeiro)
        mockMvc.perform(get("/api/budget/2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(2)))
                .andExpect(jsonPath("$.expenses", hasSize(3)))
                .andExpect(jsonPath("$.expenses[0].description").value("Luz"))
                .andExpect(jsonPath("$.expenses[0].dueDay").value(10))
                .andExpect(jsonPath("$.expenses[1].description").value("Aluguel"))
                .andExpect(jsonPath("$.expenses[1].dueDay").value(15))
                .andExpect(jsonPath("$.expenses[2].description").value("Dentista da Mãe"))
                .andExpect(jsonPath("$.expenses[2].memberLabel").value("Mãe"))
                .andExpect(jsonPath("$.totals.totalIncome").value(4100.00))
                .andExpect(jsonPath("$.totals.totalExpenses").value(2740.00))
                .andExpect(jsonPath("$.totals.freeBalance").value(1360.00));

        // Undo desfaz todo o lote de uma só vez na Lista Duplamente Encadeada
        mockMvc.perform(post("/api/history/undo?yearMonth=2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andExpect(jsonPath("$.totals.freeBalance").value(0.00));

        // Redo restaura todo o lote
        mockMvc.perform(post("/api/history/redo?yearMonth=2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(2)))
                .andExpect(jsonPath("$.expenses", hasSize(3)))
                .andExpect(jsonPath("$.totals.freeBalance").value(1360.00));
    }

    @Test
    @DisplayName("Resiliência da IA: falha na API do Gemini nunca deve exibir erro 500 cru, retornando mensagem acolhedora")
    void shouldReturnFriendlyFallbackWithout500WhenGeminiApiFails() throws Exception {
        when(financialChatClient.prompt().user(anyString()).call().content())
                .thenThrow(new RuntimeException("503 Service Unavailable from upstream Gemini model"));

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"Oi ajudante, tudo bem?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.reply", containsString("indisponível no momento")))
                .andExpect(jsonPath("$.reply", containsString("continuam funcionando")))
                .andExpect(jsonPath("$.reply", not(containsString("503 Service Unavailable"))));
    }

    @Test
    @DisplayName("Contexto da IA: deve enviar nomes dinâmicos dos moradores e modo de divisão ativo no prompt")
    void shouldIncludeDynamicMembersAndActiveSplitModeInPromptContext() throws Exception {
        mockMvc.perform(post("/api/family/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Mãe Leda\", \"yearMonth\": \"2026-11\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(patch("/api/family/split-mode")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"splitMode\": \"SO_CONTAS_DA_CASA\", \"yearMonth\": \"2026-11\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        when(financialChatClient.prompt().user(promptCaptor.capture()).call().content())
                .thenReturn("Resumo no modo Só Contas da Casa pronto!");

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"Como está nossa divisão?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true));

        String capturedPrompt = promptCaptor.getValue();
        assertTrue(capturedPrompt.contains("Mãe Leda"));
        assertTrue(capturedPrompt.contains("Só Contas da Casa"));
        assertTrue(capturedPrompt.contains("SO_CONTAS_DA_CASA"));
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

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"Quanto sobra pra cada um hoje?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(false))
                .andExpect(jsonPath("$.reply").value("Consulta #1: sobra livre verificada."));
        assertEquals(1, aiCalls.get());

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"yearMonth\": \"2026-11\", \"message\": \"  quanto sobra pra cada um hoje?  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cached").value(true))
                .andExpect(jsonPath("$.reply").value("Consulta #1: sobra livre verificada."));
        assertEquals(1, aiCalls.get());

        mockMvc.perform(patch("/api/expenses/exp-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 250.00}"))
                .andExpect(status().isOk());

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
