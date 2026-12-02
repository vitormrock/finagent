package com.vitormrock.finagent.security;

import com.vitormrock.finagent.domain.FamilyAccount;
import jakarta.servlet.http.HttpSession;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Endpoints públicos (/health, /login, /register, /images/family-union.png, /manifest.json) devem responder 200")
    void shouldAllowPublicEndpointsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Casa em Dia")));

        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/family-union.png")))
                .andExpect(content().string(containsString(FamilyAccount.MANDATORY_UNION_TERMS_QUOTE)));

        mockMvc.perform(get("/images/family-union.png"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));

        mockMvc.perform(get("/manifest.json"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/sw.js"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Cadastro deve exigir aceite explícito do Termo de União antes de concluir")
    void shouldRequireExplicitUnionTermsAcceptanceOnRegistration() throws Exception {
        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "familia_sem_aceite")
                        .param("password", "senha1234")
                        .param("displayName", "Ana")
                        .param("partnerName", "Mãe")
                        .param("acceptedUnionTerms", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/register?error=*"));
    }

    @Test
    @DisplayName("Acesso anônimo deve redirecionar / para /login e retornar 401 em /api/**")
    void shouldProtectRootAndApiEndpointsWhenUnauthenticated() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/index.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get("/api/budget/2026-11"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/expenses/exp-3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paid\": true}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Primeiro acesso da conta bootstrap deve exigir aceite do Termo de União, iniciar zerado e encerrar no /logout")
    void shouldEnforceFirstAccessUnionTermsStartZeroedAndLogoutCleanly() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "vitor")
                        .param("password", "finagent123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/union-terms"))
                .andReturn();

        HttpSession rawSession = loginResult.getRequest().getSession(false);
        assertNotNull(rawSession);
        MockHttpSession session = (MockHttpSession) rawSession;

        // Antes do aceite explícito, / redireciona para /union-terms e /api/** retorna 403
        mockMvc.perform(get("/").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/union-terms"));

        mockMvc.perform(get("/api/budget/2026-11").session(session))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/union-terms").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/family-union.png")))
                .andExpect(content().string(containsString(FamilyAccount.MANDATORY_UNION_TERMS_QUOTE)));

        // Aceite explícito do Termo de União libera o acesso
        mockMvc.perform(post("/union-terms")
                        .session(session)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("acceptedUnionTerms", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        // Conta começa 100% zerada (sem copiar seed de outros usuários)
        mockMvc.perform(get("/api/budget/2026-11").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incomes", hasSize(0)))
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andExpect(jsonPath("$.totals.totalIncome").value(0.00));

        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        mockMvc.perform(get("/api/budget/2026-11").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Form Login deve rejeitar credenciais inválidas redirecionando para /login?error")
    void shouldRejectInvalidLoginCredentials() throws Exception {
        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "vitor")
                        .param("password", "senha-incorreta"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }
}
