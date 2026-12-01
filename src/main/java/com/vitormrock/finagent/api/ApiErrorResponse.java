package com.vitormrock.finagent.api;

import java.time.Instant;

/**
 * Formato padronizado de erro para respostas HTTP da API REST.
 */
public record ApiErrorResponse(
        int status,
        String error,
        String message,
        String path,
        Instant timestamp
) {
}
