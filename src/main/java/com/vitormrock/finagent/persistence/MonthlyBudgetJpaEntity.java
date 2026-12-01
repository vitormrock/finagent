package com.vitormrock.finagent.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "monthly_budgets")
public class MonthlyBudgetJpaEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "year_month", length = 7, nullable = false, unique = true)
    private String yearMonth;

    protected MonthlyBudgetJpaEntity() {
    }

    public MonthlyBudgetJpaEntity(String id, String yearMonth) {
        this.id = id;
        this.yearMonth = yearMonth;
    }

    public String getId() {
        return id;
    }

    public String getYearMonth() {
        return yearMonth;
    }
}
