package com.vitormrock.finagent.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MultiFamilyAndUndoRedoIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Multi-família + Undo/Redo: contas iniciam zeradas, são isoladas entre usuários e suportam desfazer/refazer")
    void shouldIsolateFamiliesStartZeroedAndSupportUndoRedoHistory() throws Exception {
        MockHttpSession silvaSession = registerAndLoginFamily("familia_silva", "Vitor", "Mãe");
        MockHttpSession santosSession = registerAndLoginFamily("familia_santos", "Carla", "Tia");

        // Ambas as famílias iniciam 100% zeradas
        mockMvc.perform(get("/api/budget/2026-11").session(silvaSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Vitor"))
                .andExpect(jsonPath("$.partnerName").value("Mãe"))
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andExpect(jsonPath("$.totals.freeBalance").value(0.00));

        // Família Silva adiciona salário de R$ 4.000,00 e conta de Aluguel de R$ 1.500,00
        mockMvc.perform(post("/api/incomes")
                        .session(silvaSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-11",
                                  "description": "Meu Salário",
                                  "amount": 4000.00,
                                  "type": "CASH",
                                  "owner": "USER"
                                }
                                """))
                .andExpect(status().isCreated());

        String expenseRes = mockMvc.perform(post("/api/expenses")
                        .session(silvaSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-11",
                                  "description": "Aluguel",
                                  "amount": 1500.00,
                                  "category": "MORADIA_ESSENCIAIS",
                                  "scope": "UNIFIED"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totals.freeBalance").value(2500.00))
                .andExpect(jsonPath("$.history.canUndo").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String silvaExpenseId = JsonPath.read(expenseRes, "$.expense.id");

        // Família Santos NÃO vê os lançamentos da Família Silva e recebe 404 ao tentar alterar ou apagar
        mockMvc.perform(get("/api/budget/2026-11").session(santosSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)));

        mockMvc.perform(patch("/api/expenses/" + silvaExpenseId)
                        .session(santosSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 10.00}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/expenses/" + silvaExpenseId).session(santosSession))
                .andExpect(status().isNotFound());

        // Família Silva edita Aluguel de 1500.00 para 1600.00 (sobra cai para 2400.00)
        mockMvc.perform(patch("/api/expenses/" + silvaExpenseId)
                        .session(silvaSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 1600.00}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(2400.00));

        // Undo reverte a edição do Aluguel de volta para 1500.00 (sobra volta para 2500.00)
        mockMvc.perform(post("/api/history/undo?yearMonth=2026-11").session(silvaSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(2500.00))
                .andExpect(jsonPath("$.history.canUndo").value(true))
                .andExpect(jsonPath("$.history.canRedo").value(true));

        // Redo reaplica a edição para 1600.00 (sobra volta para 2400.00)
        mockMvc.perform(post("/api/history/redo?yearMonth=2026-11").session(silvaSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(2400.00))
                .andExpect(jsonPath("$.history.canRedo").value(false));
    }

    private MockHttpSession registerAndLoginFamily(String username, String displayName, String partnerName)
            throws Exception {
        MvcResult res = mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", username)
                        .param("password", "senhaForte123")
                        .param("displayName", displayName)
                        .param("partnerName", partnerName)
                        .param("acceptedUnionTerms", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }
}
