package com.vitormrock.finagent.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Representa a conta de uma família/usuário no sistema multi-família "Casa em Dia".
 */
public record FamilyAccount(
        String id,
        String username,
        String passwordHash,
        String displayName,
        String partnerName,
        boolean unionTermsAccepted,
        Instant unionTermsAcceptedAt,
        Instant createdAt
) {

    public static final String MANDATORY_UNION_TERMS_QUOTE =
            "Organizar e construir algo com quem você ama é maravilhoso. Não faça disso uma briga, faça disso uma união.";

    public FamilyAccount {
        Objects.requireNonNull(id, "FamilyAccount id must not be null");
        Objects.requireNonNull(username, "Username must not be null");
        Objects.requireNonNull(passwordHash, "Password hash must not be null");
        displayName = (displayName == null || displayName.isBlank()) ? "Você" : displayName.trim();
        partnerName = (partnerName == null || partnerName.isBlank()) ? "Mãe" : partnerName.trim();
        createdAt = createdAt != null ? createdAt : Instant.now();
    }
}
