package com.vitormrock.finagent.domain;

import java.util.Optional;

/**
 * Porta de persistência para contas familiares e lista dinâmica de moradores.
 */
public interface FamilyAccountRepository {

    Optional<FamilyAccount> findByUsername(String username);

    Optional<FamilyAccount> findById(String id);

    boolean existsByUsername(String username);

    FamilyAccount save(FamilyAccount account);

    FamilyAccount addMember(String userId, FamilyMember member);

    FamilyAccount removeMember(String userId, String memberId);

    FamilyAccount updateSplitMode(String userId, SplitMode splitMode);
}
