package com.vitormrock.finagent.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SpringDataMonthlyBudgetRepository extends JpaRepository<MonthlyBudgetJpaEntity, String> {

    Optional<MonthlyBudgetJpaEntity> findByUserIdAndYearMonth(String userId, String yearMonth);
}
