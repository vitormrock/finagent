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

import java.util.List;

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
class CasaEmDiaV07IntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("v0.7 Completo: moradores dinâmicos, 2 modos de divisão, vencimento, cópia de contas fixas e comparação de meses")
    void shouldSupportDynamicMembersBothSplitModesDueDaysCopyFixedAndMonthComparison() throws Exception {
        // 1. Cadastro dinâmico com 3 moradores ("Vitor", "Mãe Leda", "Tia Carla") iniciando zerado
        MvcResult regResult = mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "familia_unida_v07")
                        .param("password", "senha1234")
                        .param("memberNames", "Vitor", "Mãe Leda", "Tia Carla")
                        .param("splitMode", "CAIXA_UNICO")
                        .param("acceptedUnionTerms", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) regResult.getRequest().getSession(false);
        assertNotNull(session);

        String familyBudgetJson = mockMvc.perform(get("/api/budget/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splitMode").value("CAIXA_UNICO"))
                .andExpect(jsonPath("$.members", hasSize(3)))
                .andExpect(jsonPath("$.members[0].name").value("Vitor"))
                .andExpect(jsonPath("$.members[1].name").value("Mãe Leda"))
                .andExpect(jsonPath("$.members[2].name").value("Tia Carla"))
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andReturn()
                .getResponse()
                .getContentAsString();

        List<String> memberIds = JsonPath.read(familyBudgetJson, "$.members[*].id");
        String vitorId = memberIds.get(0);
        String ledaId = memberIds.get(1);
        String carlaId = memberIds.get(2);

        // 2. Remove o 3º morador nas configurações da casa e trabalha com Vitor + Mãe Leda
        mockMvc.perform(delete("/api/family/members/" + carlaId + "?yearMonth=2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(2)));

        // 3. Lança entradas em 2026-10: Vitor R$ 3.000,00 e Mãe Leda R$ 2.000,00
        mockMvc.perform(post("/api/incomes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-10",
                                  "description": "Salário Vitor",
                                  "amount": 3000.00,
                                  "memberId": "%s",
                                  "type": "CASH",
                                  "receiptDay": 1,
                                  "received": true
                                }
                                """.formatted(vitorId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/incomes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-10",
                                  "description": "Aposentadoria Mãe Leda",
                                  "amount": 2000.00,
                                  "memberId": "%s",
                                  "type": "CASH",
                                  "receiptDay": 5,
                                  "received": true
                                }
                                """.formatted(ledaId)))
                .andExpect(status().isCreated());

        // 4. Lança contas em 2026-10 com dias de vencimento fora de ordem (20, 5, sem dia)
        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-10",
                                  "description": "Aluguel",
                                  "amount": 1600.00,
                                  "category": "MORADIA_ESSENCIAIS",
                                  "memberId": "HOUSE",
                                  "dueDay": 20,
                                  "recurring": true,
                                  "paid": true
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-10",
                                  "description": "Conta de Luz",
                                  "amount": 200.00,
                                  "category": "MORADIA_ESSENCIAIS",
                                  "memberId": "HOUSE",
                                  "dueDay": 5,
                                  "recurring": true,
                                  "paid": false
                                }
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/expenses")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-10",
                                  "description": "Curso do Vitor",
                                  "amount": 400.00,
                                  "category": "MORADIA_ESSENCIAIS",
                                  "memberId": "%s",
                                  "recurring": false,
                                  "paid": true
                                }
                                """.formatted(vitorId)))
                .andExpect(status().isCreated());

        // 5. No modo CAIXA_UNICO: entradas 5000 - contas 2200 = 2800 -> 1400 para cada; Luz (dia 5) vem antes de Aluguel (dia 20)
        mockMvc.perform(get("/api/budget/2026-10").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses[0].description").value("Conta de Luz"))
                .andExpect(jsonPath("$.expenses[0].dueDay").value(5))
                .andExpect(jsonPath("$.expenses[1].description").value("Aluguel"))
                .andExpect(jsonPath("$.expenses[1].dueDay").value(20))
                .andExpect(jsonPath("$.expenses[2].description").value("Curso do Vitor"))
                .andExpect(jsonPath("$.totals.freeBalance").value(2800.00))
                .andExpect(jsonPath("$.memberShares[0].remainingBalance").value(1400.00))
                .andExpect(jsonPath("$.memberShares[1].remainingBalance").value(1400.00));

        // 6. Alterna para o modo SO_CONTAS_DA_CASA:
        // Contas "Da Casa" = 1600 + 200 = 1800 -> R$ 900,00 cada
        // Vitor: 3000 - 900 - 400 = R$ 1.700,00 | Mãe Leda: 2000 - 900 = R$ 1.100,00
        mockMvc.perform(patch("/api/family/split-mode")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"splitMode\": \"SO_CONTAS_DA_CASA\", \"yearMonth\": \"2026-10\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.splitMode").value("SO_CONTAS_DA_CASA"))
                .andExpect(jsonPath("$.memberShares[0].memberName").value("Vitor"))
                .andExpect(jsonPath("$.memberShares[0].remainingBalance").value(1700.00))
                .andExpect(jsonPath("$.memberShares[1].memberName").value("Mãe Leda"))
                .andExpect(jsonPath("$.memberShares[1].remainingBalance").value(1100.00));

        // 7. Abre 2026-11 copiando apenas as contas fixas de 2026-10 (Aluguel e Luz, desmarcadas como paid=false)
        mockMvc.perform(post("/api/budget/2026-11/copy-previous-fixed").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.copiedCount").value(2))
                .andExpect(jsonPath("$.budget.expenses", hasSize(2)))
                .andExpect(jsonPath("$.budget.expenses[0].description").value("Conta de Luz"))
                .andExpect(jsonPath("$.budget.expenses[0].paid").value(false))
                .andExpect(jsonPath("$.budget.expenses[1].description").value("Aluguel"))
                .andExpect(jsonPath("$.budget.expenses[1].paid").value(false));

        // Adiciona renda em 2026-11 (R$ 5.200,00) para ter sobra de R$ 3.400,00 no comparativo
        mockMvc.perform(post("/api/incomes")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "yearMonth": "2026-11",
                                  "description": "Renda Novembro",
                                  "amount": 5200.00,
                                  "memberId": "%s",
                                  "type": "CASH",
                                  "received": true
                                }
                                """.formatted(vitorId)))
                .andExpect(status().isCreated());

        // 8. Comparar Meses: deve retornar 2026-10 e 2026-11 com evolução (+600.00), pagas/pendentes e melhor mês
        mockMvc.perform(get("/api/budget/comparison").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthsCount").value(2))
                .andExpect(jsonPath("$.bestMonth").value("2026-11"))
                .andExpect(jsonPath("$.averageFreeBalance").value(3100.00))
                .andExpect(jsonPath("$.months[0].yearMonth").value("2026-10"))
                .andExpect(jsonPath("$.months[0].paidExpenses").value(2000.00))
                .andExpect(jsonPath("$.months[0].pendingExpenses").value(200.00))
                .andExpect(jsonPath("$.months[0].freeBalance").value(2800.00))
                .andExpect(jsonPath("$.months[1].yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.months[1].paidExpenses").value(0.00))
                .andExpect(jsonPath("$.months[1].pendingExpenses").value(1800.00))
                .andExpect(jsonPath("$.months[1].freeBalance").value(3400.00))
                .andExpect(jsonPath("$.months[1].balanceDeltaFromPrevious").value(600.00));
    }
}
