package com.vitormrock.finagent.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BudgetControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("GET /api/budget/2026-11 deve retornar o orçamento oficial 11/26 com todos os cálculos exatos")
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
    @DisplayName("GET /api/budget/{yearMonth} deve retornar 404 para mês inexistente")
    void shouldReturn404WhenBudgetDoesNotExist() throws Exception {
        mockMvc.perform(get("/api/budget/2026-12").accept(MediaType.APPLICATION_JSON))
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
    @DisplayName("GET /index.html deve servir estaticamente a cópia fiel de docs/prototype.html")
    void shouldServeStaticPrototypeIndexHtml() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("FinAgent — Controle Unificado 11/26")));
    }
}
