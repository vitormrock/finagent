package com.vitormrock.finagent.ai;

/**
 * Exceção lançada quando a variável de ambiente GEMINI_API_KEY não foi configurada.
 */
public class AiConfigurationException extends RuntimeException {

    public AiConfigurationException(String message) {
        super(message);
    }
}
