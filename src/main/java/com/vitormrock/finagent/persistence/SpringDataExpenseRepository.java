package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataExpenseRepository extends JpaRepository<ExpenseJpaEntity, String> {

    @Query("SELECT e FROM ExpenseJpaEntity e WHERE e.budget.id = :budgetId ORDER BY CASE WHEN e.dueDay IS NULL THEN 1 ELSE 0 END ASC, e.dueDay ASC, e.sortOrder ASC, e.id ASC")
    List<ExpenseJpaEntity> findByBudgetIdOrderedByDueDay(@Param("budgetId") String budgetId);

    @Query("SELECT e FROM ExpenseJpaEntity e JOIN FETCH e.budget b WHERE e.id = :id AND b.user.id = :userId")
    Optional<ExpenseJpaEntity> findWithBudgetByIdAndUserId(@Param("id") String id, @Param("userId") String userId);

    @Query("SELECT COALESCE(MAX(e.sortOrder), 0) FROM ExpenseJpaEntity e WHERE e.budget.id = :budgetId")
    int findMaxSortOrderByBudgetId(@Param("budgetId") String budgetId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ExpenseJpaEntity e SET e.memberId = null WHERE e.memberId = :memberId AND e.budget.id IN (SELECT b.id FROM MonthlyBudgetJpaEntity b WHERE b.user.id = :userId)")
    int clearMemberReferenceForUser(@Param("memberId") String memberId, @Param("userId") String userId);
}
