package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaFamilyAccountRepositoryAdapter implements FamilyAccountRepository {

    private final SpringDataFamilyUserRepository userJpaRepository;

    public JpaFamilyAccountRepositoryAdapter(SpringDataFamilyUserRepository userJpaRepository) {
        this.userJpaRepository = userJpaRepository;
    }

    @Override
    public Optional<FamilyAccount> findByUsername(String username) {
        return userJpaRepository.findByUsername(username).map(FamilyUserJpaEntity::toDomain);
    }

    @Override
    public Optional<FamilyAccount> findById(String id) {
        return userJpaRepository.findById(id).map(FamilyUserJpaEntity::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return userJpaRepository.existsByUsername(username);
    }

    @Override
    public FamilyAccount save(FamilyAccount account) {
        FamilyUserJpaEntity entity = FamilyUserJpaEntity.fromDomain(account);
        return userJpaRepository.saveAndFlush(entity).toDomain();
    }
}
