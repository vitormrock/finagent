package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Serviço de domínio para cadastro isolado de famílias (iniciando zerado) e aceite explícito
 * do Termo de União obrigatório.
 */
@Service
public class FamilyAccountService {

    private final FamilyAccountRepository accountRepository;

    public FamilyAccountService(FamilyAccountRepository accountRepository) {
        this.accountRepository = Objects.requireNonNull(accountRepository);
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

        Instant now = Instant.now();
        FamilyAccount account = new FamilyAccount(
                "usr-" + UUID.randomUUID(),
                normalized,
                passwordHash,
                displayName,
                partnerName,
                true,
                now,
                now
        );
        // Cada nova família começa 100% zerada: nenhum orçamento ou conta seed é copiado.
        return accountRepository.save(account);
    }

    @Transactional
    public FamilyAccount ensureBootstrapAccountExists(String username, String passwordHash) {
        String normalized = normalizeUsername(username);
        return accountRepository.findByUsername(normalized)
                .orElseGet(() -> accountRepository.save(new FamilyAccount(
                        "usr-" + UUID.randomUUID(),
                        normalized,
                        passwordHash,
                        "Você",
                        "Mãe",
                        false,
                        null,
                        Instant.now()
                )));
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
                current.createdAt()
        );
        return accountRepository.save(updated);
    }

    /**
     * Resolve a conta do usuário autenticado (provisionando conta vazia caso venha de @WithMockUser em testes).
     */
    @Transactional
    public FamilyAccount resolveOrProvisionUser(String username, String fallbackPasswordHash) {
        String normalized = normalizeUsername(username);
        return accountRepository.findByUsername(normalized)
                .orElseGet(() -> accountRepository.save(new FamilyAccount(
                        "usr-" + UUID.randomUUID(),
                        normalized,
                        fallbackPasswordHash,
                        "Você",
                        "Mãe",
                        true,
                        Instant.now(),
                        Instant.now()
                )));
    }

    public static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
