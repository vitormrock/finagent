package com.vitormrock.finagent.domain;

import java.util.Optional;

/**
 * Porta de persistência para contas familiares do sistema multi-família.
 */
public interface FamilyAccountRepository {

    Optional<FamilyAccount> findByUsername(String username);

    Optional<FamilyAccount> findById(String id);

    boolean existsByUsername(String username);

    FamilyAccount save(FamilyAccount account);
}
