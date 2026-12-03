package com.vitormrock.finagent.domain;

import java.util.Objects;

/**
 * Representa um morador cadastrado na casa/família (ex: "Vitor", "Mãe Leda", etc.).
 */
public record FamilyMember(
        String id,
        String name,
        int sortOrder,
        boolean active
) {
    public FamilyMember {
        Objects.requireNonNull(id, "FamilyMember id must not be null");
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("O nome do morador não pode ser vazio.");
        }
        name = name.trim();
    }
}
