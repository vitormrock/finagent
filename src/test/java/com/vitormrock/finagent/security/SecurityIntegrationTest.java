package com.vitormrock.finagent.security;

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

import static org.hamcrest.Matchers.containsString;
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
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Endpoints públicos (/health, /login, /manifest.json, /sw.js e /icons/**) devem responder 200 sem login")
    void shouldAllowPublicEndpointsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Entrar no Painel")));

        mockMvc.perform(get("/manifest.json"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/sw.js"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/icons/icon-192.png"))
                .andExpect(status().isOk());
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

        mockMvc.perform(post("/api/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\": \"oi\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Form Login deve autenticar sessão para chamadas fetch() (GET/POST) e encerrar sessão no /logout")
    void shouldLoginEstablishSessionForFetchCallsAndLogout() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("username", "vitor")
                        .param("password", "finagent123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andReturn();

        HttpSession rawSession = loginResult.getRequest().getSession(false);
        assertNotNull(rawSession);
        MockHttpSession session = (MockHttpSession) rawSession;

        // Valida acesso autenticado ao painel e às chamadas fetch() GET e POST usando a sessão
        mockMvc.perform(get("/index.html").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sair")));

        mockMvc.perform(get("/api/budget/2026-11").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.freeBalance").value(1437.92));

        mockMvc.perform(post("/api/simulate/purchase")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\": 65.00, \"scope\": \"USER_SHARE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.semaphore").value("SAFE"));

        // Encerra a sessão via POST /logout
        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));

        // Confirma que a sessão anterior não acessa mais /api/**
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
