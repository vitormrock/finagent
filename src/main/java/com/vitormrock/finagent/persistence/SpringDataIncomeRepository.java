package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataIncomeRepository extends JpaRepository<IncomeJpaEntity, String> {

    List<IncomeJpaEntity> findByBudgetIdOrderBySortOrderAscIdAsc(String budgetId);

    @Query("SELECT i FROM IncomeJpaEntity i JOIN FETCH i.budget WHERE i.id = :id")
    Optional<IncomeJpaEntity> findWithBudgetById(@Param("id") String id);

    @Query("SELECT COALESCE(MAX(i.sortOrder), 0) FROM IncomeJpaEntity i WHERE i.budget.id = :budgetId")
    int findMaxSortOrderByBudgetId(@Param("budgetId") String budgetId);
}
