package com.vitormrock.finagent.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.YearMonth;

/**
 * DTO de entrada para conversa com o Consultor Financeiro IA (POST /api/chat).
 */
public record ChatRequest(
        YearMonth yearMonth,

        @NotBlank(message = "A mensagem enviada ao Consultor IA é obrigatória")
        @Size(max = 2000, message = "A mensagem deve ter no máximo 2000 caracteres")
        String message
) {
}
