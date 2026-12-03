package com.vitormrock.finagent.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Representa a conta de uma família/usuário no sistema multi-família "Casa em Dia",
 * incluindo sua lista dinâmica de moradores e o modo de divisão escolhido.
 */
public record FamilyAccount(
        String id,
        String username,
        String passwordHash,
        String displayName,
        String partnerName,
        boolean unionTermsAccepted,
        Instant unionTermsAcceptedAt,
        Instant createdAt,
        SplitMode splitMode,
        List<FamilyMember> members
) {

    public static final String MANDATORY_UNION_TERMS_QUOTE =
            "Organizar e construir algo com quem você ama é maravilhoso. Não faça disso uma briga, faça disso uma união.";

    public static final String HOUSE_SHARED_KEY = "HOUSE";
    public static final String HOUSE_SHARED_LABEL = "Da Casa";

    public FamilyAccount {
        Objects.requireNonNull(id, "FamilyAccount id must not be null");
        Objects.requireNonNull(username, "Username must not be null");
        Objects.requireNonNull(passwordHash, "Password hash must not be null");
        displayName = (displayName == null || displayName.isBlank()) ? "Você" : displayName.trim();
        partnerName = partnerName == null ? "" : partnerName.trim();
        createdAt = createdAt != null ? createdAt : Instant.now();
        splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;

        if (members == null || members.isEmpty()) {
            List<FamilyMember> fallback = new ArrayList<>();
            fallback.add(new FamilyMember("mbr-" + id + "-1", displayName, 1, true));
            if (!partnerName.isBlank()) {
                fallback.add(new FamilyMember("mbr-" + id + "-2", partnerName, 2, true));
            }
            members = List.copyOf(fallback);
        } else {
            List<FamilyMember> activeMembers = members.stream()
                    .filter(FamilyMember::active)
                    .toList();
            members = activeMembers.isEmpty() ? List.copyOf(members) : List.copyOf(activeMembers);
            displayName = members.getFirst().name();
            partnerName = members.size() >= 2 ? members.get(1).name() : "";
        }
    }

    public FamilyAccount(
            String id,
            String username,
            String passwordHash,
            String displayName,
            String partnerName,
            boolean unionTermsAccepted,
            Instant unionTermsAcceptedAt,
            Instant createdAt
    ) {
        this(
                id,
                username,
                passwordHash,
                displayName,
                partnerName == null ? "Mãe" : partnerName,
                unionTermsAccepted,
                unionTermsAcceptedAt,
                createdAt,
                SplitMode.CAIXA_UNICO,
                null
        );
    }

    public Optional<FamilyMember> findMemberById(String memberId) {
        if (memberId == null || memberId.isBlank()) {
            return Optional.empty();
        }
        return members.stream()
                .filter(member -> member.id().equals(memberId.trim()))
                .findFirst();
    }

    public String resolveMemberName(String memberId) {
        return findMemberById(memberId)
                .map(FamilyMember::name)
                .orElse(HOUSE_SHARED_LABEL);
    }

    public String memberNamesJoined() {
        return members.stream()
                .map(FamilyMember::name)
                .collect(Collectors.joining(", "));
    }
}
