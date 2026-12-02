package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataExpenseRepository extends JpaRepository<ExpenseJpaEntity, String> {

    List<ExpenseJpaEntity> findByBudgetIdOrderBySortOrderAscIdAsc(String budgetId);

    @Query("SELECT e FROM ExpenseJpaEntity e JOIN FETCH e.budget b WHERE e.id = :id AND b.user.id = :userId")
    Optional<ExpenseJpaEntity> findWithBudgetByIdAndUserId(@Param("id") String id, @Param("userId") String userId);

    @Query("SELECT COALESCE(MAX(e.sortOrder), 0) FROM ExpenseJpaEntity e WHERE e.budget.id = :budgetId")
    int findMaxSortOrderByBudgetId(@Param("budgetId") String budgetId);
}
