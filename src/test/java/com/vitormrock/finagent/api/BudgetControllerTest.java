package com.vitormrock.finagent.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "cenario_11_26")
@Transactional
class BudgetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/budget/2026-11 deve retornar o cenário de referência 11/26 populado via Flyway")
    void shouldReturnOfficialNovember2026Budget() throws Exception {
        mockMvc.perform(get("/api/budget/2026-11").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.yearMonth").value("2026-11"))
                .andExpect(jsonPath("$.incomes", hasSize(6)))
                .andExpect(jsonPath("$.expenses", hasSize(14)))
                .andExpect(jsonPath("$.totals.cashIncome").value(5550.00))
                .andExpect(jsonPath("$.totals.foodVoucherIncome").value(500.00))
                .andExpect(jsonPath("$.totals.totalIncome").value(6050.00))
                .andExpect(jsonPath("$.totals.totalExpenses").value(4612.08))
                .andExpect(jsonPath("$.totals.freeBalance").value(1437.92))
                .andExpect(jsonPath("$.foodVoucher.coveredByVoucher").value(500.00))
                .andExpect(jsonPath("$.foodVoucher.paidFromCash").value(0.00))
                .andExpect(jsonPath("$.split.splitEach").value(718.96))
                .andExpect(jsonPath("$.split.userShare").value(718.96))
                .andExpect(jsonPath("$.split.motherShare").value(718.96))
                .andExpect(jsonPath("$.projection.excludedInstallmentsTotal").value(489.90))
                .andExpect(jsonPath("$.projection.projectedExpenses").value(4122.18))
                .andExpect(jsonPath("$.projection.projectedFreeBalance").value(1927.82))
                .andExpect(jsonPath("$.projection.projectedSplitEach").value(963.91))
                .andExpect(jsonPath("$.projection.projectedUserShare").value(963.91))
                .andExpect(jsonPath("$.projection.projectedMotherShare").value(963.91))
                .andExpect(jsonPath("$.projection.monthlyGainPerPerson").value(244.95));
    }

    @Test
    @DisplayName("PATCH /api/expenses/exp-3 deve editar centavos da conta de Luz (300.00 -> 274.35) e recalcular a divisão 50/50 para 731.79")
    void shouldUpdateElectricityExpenseCentsAndRecalculate5050SplitAutomatically() throws Exception {
        String patchPayload = """
                {
                  "amount": 274.35,
                  "paid": true
                }
                """;

        mockMvc.perform(patch("/api/expenses/exp-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expense.id").value("exp-3"))
                .andExpect(jsonPath("$.expense.amount").value(274.35))
                .andExpect(jsonPath("$.expense.paid").value(true))
                .andExpect(jsonPath("$.totals.totalExpenses").value(4586.43))
                .andExpect(jsonPath("$.totals.freeBalance").value(1463.57))
                .andExpect(jsonPath("$.split.splitEach").value(731.79))
                .andExpect(jsonPath("$.split.userShare").value(731.79))
                .andExpect(jsonPath("$.split.motherShare").value(731.79));

        mockMvc.perform(get("/api/budget/2026-11"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalExpenses").value(4586.43))
                .andExpect(jsonPath("$.totals.freeBalance").value(1463.57))
                .andExpect(jsonPath("$.split.userShare").value(731.79))
                .andExpect(jsonPath("$.split.motherShare").value(731.79));
    }

    @Test
    @DisplayName("PATCH /api/incomes/inc-2 deve marcar entrada como recebida e atualizar valor real")
    void shouldUpdateIncomeAndRecalculateBudget() throws Exception {
        String patchPayload = """
                {
                  "amount": 700.00,
                  "received": true
                }
                """;

        mockMvc.perform(patch("/api/incomes/inc-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(patchPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.income.id").value("inc-2"))
                .andExpect(jsonPath("$.income.amount").value(700.00))
                .andExpect(jsonPath("$.income.received").value(true))
                .andExpect(jsonPath("$.totals.totalIncome").value(6100.00))
                .andExpect(jsonPath("$.totals.freeBalance").value(1487.92))
                .andExpect(jsonPath("$.split.userShare").value(743.96))
                .andExpect(jsonPath("$.split.motherShare").value(743.96));
    }

    @Test
    @DisplayName("POST /api/expenses e DELETE /api/expenses/{id} devem criar e remover despesa individual recalculando saldos")
    void shouldCreateAndDeleteIndividualExpense() throws Exception {
        String createPayload = """
                {
                  "yearMonth": "2026-11",
                  "description": "Shampoo para Vanessa",
                  "amount": 65.00,
                  "category": "COMPRAS_PARCELAMENTOS",
                  "scope": "USER_SHARE",
                  "note": "Compra individual"
                }
                """;

        String responseBody = mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expense.description").value("Shampoo para Vanessa"))
                .andExpect(jsonPath("$.expense.amount").value(65.00))
                .andExpect(jsonPath("$.expense.scope").value("USER_SHARE"))
                .andExpect(jsonPath("$.totals.totalExpenses").value(4677.08))
                .andExpect(jsonPath("$.totals.freeBalance").value(1372.92))
                .andExpect(jsonPath("$.split.userShare").value(653.96))
                .andExpect(jsonPath("$.split.motherShare").value(718.96))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String createdId = JsonPath.read(responseBody, "$.expense.id");

        mockMvc.perform(delete("/api/expenses/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.totalExpenses").value(4612.08))
                .andExpect(jsonPath("$.split.userShare").value(718.96));
    }

    @Test
    @DisplayName("POST /api/simulate/purchase deve retornar semáforo SAFE e novo saldo para compra de R$ 65,00")
    void shouldSimulatePurchaseReturningSemaphoreAndBalances() throws Exception {
        String payload = """
                {
                  "yearMonth": "2026-11",
                  "description": "Shampoo para Vanessa",
                  "amount": 65.00,
                  "scope": "USER_SHARE"
                }
                """;

        mockMvc.perform(post("/api/simulate/purchase")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semaphore").value("SAFE"))
                .andExpect(jsonPath("$.balanceBefore").value(718.96))
                .andExpect(jsonPath("$.balanceAfter").value(653.96))
                .andExpect(jsonPath("$.newMotherShare").value(718.96));
    }

    @Test
    @DisplayName("POST /api/simulate/salary deve simular aumento salarial e retornar alocação 50/30/20")
    void shouldSimulateSalaryReturning503020Allocation() throws Exception {
        String payload = """
                {
                  "yearMonth": "2026-11",
                  "newUserSalary": 3500.00,
                  "removeBankDiscount": false,
                  "excludeInstallments": false
                }
                """;

        mockMvc.perform(post("/api/simulate/salary")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulatedFreeBalance").value(2837.92))
                .andExpect(jsonPath("$.simulatedUserShare").value(1418.96))
                .andExpect(jsonPath("$.userExtraGain").value(700.00))
                .andExpect(jsonPath("$.allocation503020.emergencyReserve50").value(350.00))
                .andExpect(jsonPath("$.allocation503020.emergencyReserveAnnual").value(4200.00))
                .andExpect(jsonPath("$.allocation503020.goalsAndInstallments30").value(210.00))
                .andExpect(jsonPath("$.allocation503020.leisure20").value(140.00));
    }

    @Test
    @DisplayName("Validação @Valid deve retornar 400 Bad Request para payload inválido em POST /api/expenses")
    void shouldReturn400ForInvalidCreateExpenseRequest() throws Exception {
        String invalidPayload = """
                {
                  "description": "",
                  "amount": -10.00
                }
                """;

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Mês ainda sem lançamentos retorna orçamento zerado (200) e despesa inexistente retorna 404")
    void shouldReturnZeroedBudgetForEmptyMonthAnd404ForMissingExpense() throws Exception {
        mockMvc.perform(get("/api/budget/2026-12").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andExpect(jsonPath("$.totals.totalIncome").value(0.00))
                .andExpect(jsonPath("$.totals.freeBalance").value(0.00));

        mockMvc.perform(patch("/api/expenses/exp-inexistente")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\": true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET /api/budget/{yearMonth} deve retornar 400 para formato inválido de YearMonth")
    void shouldReturn400WhenYearMonthIsInvalid() throws Exception {
        mockMvc.perform(get("/api/budget/invalido").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("Frontend PWA Casa em Dia: /index.html, paleta escura quente, autocomplete, Undo/Redo e assets")
    void shouldServePwaFrontendAssetsAndCasaEmDiaTheme() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Casa em Dia")))
                .andExpect(content().string(containsString("#14110F")))
                .andExpect(content().string(containsString("#1F1A17")))
                .andExpect(content().string(containsString("#C96442")))
                .andExpect(content().string(containsString("#D9A04E")))
                .andExpect(content().string(containsString("#38A169")))
                .andExpect(content().string(containsString("account-suggestions")))
                .andExpect(content().string(containsString("/api/history/undo")))
                .andExpect(content().string(containsString("/api/history/redo")))
                .andExpect(content().string(containsString("/api/chat")))
                .andExpect(content().string(containsString("budgetMutated")))
                .andExpect(content().string(containsString("action=\"/logout\"")));

        mockMvc.perform(get("/manifest.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.short_name").value("FinAgent"))
                .andExpect(jsonPath("$.theme_color").value("#14110F"))
                .andExpect(jsonPath("$.display").value("standalone"));

        mockMvc.perform(get("/sw.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CACHE_NAME")));

        mockMvc.perform(get("/icons/icon-192.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));
    }
}
