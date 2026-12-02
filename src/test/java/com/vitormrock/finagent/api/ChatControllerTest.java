package com.vitormrock.finagent.api;

import com.vitormrock.finagent.ai.FinancialTools;
import com.vitormrock.finagent.domain.Money;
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

import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "vitor")
@Transactional
class ChatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FinancialTools financialTools;

    @MockitoBean(name = "financialChatClient", answers = Answers.RETURNS_DEEP_STUBS)
    private ChatClient financialChatClient;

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
                .andExpect(jsonPath("$.executedTools", contains("updateExpense")))
                .andExpect(jsonPath("$.reply").value("Atualizei a conta de **Luz** para **R$ 268,50**! Agora sobram **R$ 734,71** para cada um."));

        mockMvc.perform(get("/api/budget/2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(1469.42))
                .andExpect(jsonPath("$.split.userShare").value(734.71));
    }

    @Test
    @DisplayName("POST /api/chat deve retornar budgetMutated=false em consultas/simulações sem alteração no banco")
    void shouldReturnMutatedFalseWhenAgentOnlyReadsOrSimulates() throws Exception {
        when(financialChatClient.prompt().user(anyString()).call().content()).thenAnswer(invocation -> {
            financialTools.getBudgetSummary("2026-11");
            return "Sua sobra livre atual é de **R$ 1.437,92** (**R$ 718,96** para cada).";
        });

        String payload = """
                {
                  "message": "Quanto sobra pra mim hoje?"
                }
                """;

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.budgetMutated").value(false))
                .andExpect(jsonPath("$.executedTools", contains("getBudgetSummary")));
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
