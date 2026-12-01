package com.vitormrock.finagent.domain;

/**
 * Exceção lançada quando um item financeiro (despesa ou entrada) não é encontrado pelo identificador.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String resourceName, String id) {
        super(resourceName + " não encontrado(a) para o id: " + id);
    }
}
