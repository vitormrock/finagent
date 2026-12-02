package com.vitormrock.finagent.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint público de healthcheck (GET /health) para monitoramento no Render.
 */
@RestController
public class HealthController {

    public record HealthResponse(String status) {
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return new HealthResponse("UP");
    }
}
