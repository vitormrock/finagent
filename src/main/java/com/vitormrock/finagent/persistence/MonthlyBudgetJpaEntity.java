package com.vitormrock.finagent.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "monthly_budgets",
        uniqueConstraints = @UniqueConstraint(name = "uq_budgets_user_period", columnNames = {"user_id", "year_month"})
)
public class MonthlyBudgetJpaEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private FamilyUserJpaEntity user;

    @Column(name = "year_month", length = 7, nullable = false)
    private String yearMonth;

    protected MonthlyBudgetJpaEntity() {
    }

    public MonthlyBudgetJpaEntity(String id, FamilyUserJpaEntity user, String yearMonth) {
        this.id = id;
        this.user = user;
        this.yearMonth = yearMonth;
    }

    public String getId() {
        return id;
    }

    public FamilyUserJpaEntity getUser() {
        return user;
    }

    public String getYearMonth() {
        return yearMonth;
    }
}
