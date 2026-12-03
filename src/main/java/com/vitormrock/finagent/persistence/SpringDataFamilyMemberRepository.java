package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SpringDataFamilyMemberRepository extends JpaRepository<FamilyMemberJpaEntity, String> {

    List<FamilyMemberJpaEntity> findByUserIdAndActiveTrueOrderBySortOrderAscIdAsc(String userId);

    Optional<FamilyMemberJpaEntity> findByIdAndUserId(String id, String userId);
}
