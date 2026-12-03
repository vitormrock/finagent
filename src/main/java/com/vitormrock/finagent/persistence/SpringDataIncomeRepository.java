package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataIncomeRepository extends JpaRepository<IncomeJpaEntity, String> {

    List<IncomeJpaEntity> findByBudgetIdOrderBySortOrderAscIdAsc(String budgetId);

    @Query("SELECT i FROM IncomeJpaEntity i JOIN FETCH i.budget b WHERE i.id = :id AND b.user.id = :userId")
    Optional<IncomeJpaEntity> findWithBudgetByIdAndUserId(@Param("id") String id, @Param("userId") String userId);

    @Query("SELECT COALESCE(MAX(i.sortOrder), 0) FROM IncomeJpaEntity i WHERE i.budget.id = :budgetId")
    int findMaxSortOrderByBudgetId(@Param("budgetId") String budgetId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE IncomeJpaEntity i SET i.memberId = null WHERE i.memberId = :memberId AND i.budget.id IN (SELECT b.id FROM MonthlyBudgetJpaEntity b WHERE b.user.id = :userId)")
    int clearMemberReferenceForUser(@Param("memberId") String memberId, @Param("userId") String userId);
}
