package com.vitormrock.finagent.domain;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Serviço de domínio para cadastro isolado de famílias (iniciando zerado), gestão da lista
 * dinâmica de moradores, modo de divisão e aceite explícito do Termo de União obrigatório.
 */
@Service
public class FamilyAccountService {

    private final FamilyAccountRepository accountRepository;
    private final List<BudgetMutationListener> mutationListeners;

    public FamilyAccountService(FamilyAccountRepository accountRepository) {
        this(accountRepository, List.of());
    }

    @Autowired
    public FamilyAccountService(
            FamilyAccountRepository accountRepository,
            List<BudgetMutationListener> mutationListeners
    ) {
        this.accountRepository = Objects.requireNonNull(accountRepository);
        this.mutationListeners = mutationListeners != null ? List.copyOf(mutationListeners) : List.of();
    }

    @Transactional(readOnly = true)
    public Optional<FamilyAccount> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return accountRepository.findByUsername(normalizeUsername(username));
    }

    @Transactional
    public FamilyAccount registerNewFamily(
            String username,
            String passwordHash,
            String displayName,
            String partnerName,
            boolean acceptedUnionTerms
    ) {
        List<String> names = new ArrayList<>();
        if (displayName != null && !displayName.isBlank()) {
            names.add(displayName.trim());
        }
        if (partnerName != null && !partnerName.isBlank()) {
            names.add(partnerName.trim());
        }
        if (names.isEmpty()) {
            names.add("Você");
            names.add("Mãe");
        }
        return registerNewFamily(username, passwordHash, names, SplitMode.CAIXA_UNICO, acceptedUnionTerms);
    }

    @Transactional
    public FamilyAccount registerNewFamily(
            String username,
            String passwordHash,
            List<String> memberNames,
            SplitMode splitMode,
            boolean acceptedUnionTerms
    ) {
        if (!acceptedUnionTerms) {
            throw new IllegalArgumentException(
                    "É obrigatório aceitar o Termo de União antes de concluir o cadastro."
            );
        }
        if (username == null || username.trim().length() < 3) {
            throw new IllegalArgumentException("O nome de usuário deve ter pelo menos 3 caracteres.");
        }
        String normalized = normalizeUsername(username);
        if (accountRepository.existsByUsername(normalized)) {
            throw new IllegalArgumentException("Já existe uma conta cadastrada com este nome de usuário.");
        }

        List<String> sanitizedNames = sanitizeMemberNames(memberNames);
        if (sanitizedNames.isEmpty()) {
            throw new IllegalArgumentException("Informe pelo menos o nome de 1 morador da casa.");
        }

        String accountId = "usr-" + UUID.randomUUID();
        List<FamilyMember> members = new ArrayList<>();
        for (int i = 0; i < sanitizedNames.size(); i++) {
            members.add(new FamilyMember(
                    "mbr-" + UUID.randomUUID(),
                    sanitizedNames.get(i),
                    i + 1,
                    true
            ));
        }

        String primaryName = members.getFirst().name();
        String secondaryName = members.size() >= 2 ? members.get(1).name() : "";

        Instant now = Instant.now();
        FamilyAccount account = new FamilyAccount(
                accountId,
                normalized,
                passwordHash,
                primaryName,
                secondaryName,
                true,
                now,
                now,
                splitMode != null ? splitMode : SplitMode.CAIXA_UNICO,
                members
        );
        // Cada nova família começa 100% zerada: nenhum orçamento ou conta seed é copiado.
        return accountRepository.save(account);
    }

    @Transactional
    public FamilyAccount ensureBootstrapAccountExists(String username, String passwordHash) {
        String normalized = normalizeUsername(username);
        return accountRepository.findByUsername(normalized)
                .orElseGet(() -> {
                    String id = "usr-" + UUID.randomUUID();
                    List<FamilyMember> defaultMembers = List.of(
                            new FamilyMember("mbr-" + UUID.randomUUID(), "Você", 1, true),
                            new FamilyMember("mbr-" + UUID.randomUUID(), "Mãe", 2, true)
                    );
                    return accountRepository.save(new FamilyAccount(
                            id,
                            normalized,
                            passwordHash,
                            "Você",
                            "Mãe",
                            false,
                            null,
                            Instant.now(),
                            SplitMode.CAIXA_UNICO,
                            defaultMembers
                    ));
                });
    }

    @Transactional
    public FamilyAccount acceptUnionTerms(String username, boolean acceptedExplicitly) {
        if (!acceptedExplicitly) {
            throw new IllegalArgumentException(
                    "Confirme o aceite explícito do Termo de União para entrar no painel."
            );
        }
        String normalized = normalizeUsername(username);
        FamilyAccount current = accountRepository.findByUsername(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", normalized));

        if (current.unionTermsAccepted()) {
            return current;
        }

        FamilyAccount updated = new FamilyAccount(
                current.id(),
                current.username(),
                current.passwordHash(),
                current.displayName(),
                current.partnerName(),
                true,
                Instant.now(),
                current.createdAt(),
                current.splitMode(),
                current.members()
        );
        return accountRepository.save(updated);
    }

    @Transactional
    public FamilyAccount addMember(FamilyAccount account, String rawName) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        if (rawName == null || rawName.trim().isEmpty()) {
            throw new IllegalArgumentException("Informe o nome do morador para adicionar.");
        }
        String trimmedName = rawName.trim();
        if (trimmedName.length() > 100) {
            throw new IllegalArgumentException("O nome do morador deve ter no máximo 100 caracteres.");
        }

        boolean duplicate = account.members().stream()
                .anyMatch(m -> m.name().equalsIgnoreCase(trimmedName));
        if (duplicate) {
            throw new IllegalArgumentException("Já existe um morador com o nome '" + trimmedName + "' nesta casa.");
        }

        int nextSortOrder = account.members().stream()
                .mapToInt(FamilyMember::sortOrder)
                .max()
                .orElse(0) + 1;

        FamilyMember created = new FamilyMember(
                "mbr-" + UUID.randomUUID(),
                trimmedName,
                nextSortOrder,
                true
        );
        FamilyAccount updated = accountRepository.addMember(account.id(), created);
        notifyMutationListeners(account.id());
        return updated;
    }

    @Transactional
    public FamilyAccount removeMember(FamilyAccount account, String memberId) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        if (memberId == null || memberId.isBlank()) {
            throw new IllegalArgumentException("Informe o identificador do morador.");
        }
        if (account.findMemberById(memberId).isEmpty()) {
            throw new ResourceNotFoundException("Morador", memberId);
        }
        if (account.members().size() <= 1) {
            throw new IllegalArgumentException("A casa precisa manter pelo menos 1 morador cadastrado.");
        }

        FamilyAccount updated = accountRepository.removeMember(account.id(), memberId.trim());
        notifyMutationListeners(account.id());
        return updated;
    }

    @Transactional
    public FamilyAccount updateSplitMode(FamilyAccount account, SplitMode splitMode) {
        Objects.requireNonNull(account, "FamilyAccount must not be null");
        Objects.requireNonNull(splitMode, "SplitMode must not be null");

        FamilyAccount updated = accountRepository.updateSplitMode(account.id(), splitMode);
        notifyMutationListeners(account.id());
        return updated;
    }

    /**
     * Resolve a conta do usuário autenticado (provisionando conta vazia caso venha de @WithMockUser em testes).
     */
    @Transactional
    public FamilyAccount resolveOrProvisionUser(String username, String fallbackPasswordHash) {
        String normalized = normalizeUsername(username);
        return accountRepository.findByUsername(normalized)
                .orElseGet(() -> {
                    String id = "usr-" + UUID.randomUUID();
                    List<FamilyMember> defaultMembers = List.of(
                            new FamilyMember("mbr-" + UUID.randomUUID(), "Você", 1, true),
                            new FamilyMember("mbr-" + UUID.randomUUID(), "Mãe", 2, true)
                    );
                    return accountRepository.save(new FamilyAccount(
                            id,
                            normalized,
                            fallbackPasswordHash,
                            "Você",
                            "Mãe",
                            true,
                            Instant.now(),
                            Instant.now(),
                            SplitMode.CAIXA_UNICO,
                            defaultMembers
                    ));
                });
    }

    public static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private List<String> sanitizeMemberNames(List<String> rawNames) {
        if (rawNames == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        Set<String> seenLower = new LinkedHashSet<>();
        for (String raw : rawNames) {
            if (raw == null) {
                continue;
            }
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > 100) {
                throw new IllegalArgumentException("Cada nome de morador deve ter no máximo 100 caracteres.");
            }
            String lower = trimmed.toLowerCase(Locale.ROOT);
            if (seenLower.add(lower)) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private void notifyMutationListeners(String userId) {
        for (BudgetMutationListener listener : mutationListeners) {
            listener.onUserBudgetMutated(userId);
        }
    }
}
