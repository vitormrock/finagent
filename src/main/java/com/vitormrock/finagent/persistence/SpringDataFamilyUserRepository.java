package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataFamilyUserRepository extends JpaRepository<FamilyUserJpaEntity, String> {

    Optional<FamilyUserJpaEntity> findByUsername(String username);

    boolean existsByUsername(String username);
}
