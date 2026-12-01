package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;

@Entity
@Table(name = "expenses")
public class ExpenseJpaEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "budget_id", nullable = false)
    private MonthlyBudgetJpaEntity budget;

    @Column(name = "description", length = 160, nullable = false)
    private String description;

    @Column(name = "amount", precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "category", length = 40, nullable = false)
    private ExpenseCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "scope", length = 32, nullable = false)
    private ExpenseScope scope;

    @Column(name = "paid", nullable = false)
    private boolean paid;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "exclude_in_projection", nullable = false)
    private boolean excludeInProjection;

    @Column(name = "note", length = 255, nullable = false)
    private String note;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected ExpenseJpaEntity() {
    }

    public ExpenseJpaEntity(
            String id,
            MonthlyBudgetJpaEntity budget,
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseScope scope,
            boolean paid,
            boolean active,
            boolean excludeInProjection,
            String note,
            int sortOrder
    ) {
        this.id = id;
        this.budget = budget;
        this.description = description;
        this.amount = Money.scale(amount);
        this.category = category;
        this.scope = scope;
        this.paid = paid;
        this.active = active;
        this.excludeInProjection = excludeInProjection;
        this.note = note == null ? "" : note;
        this.sortOrder = sortOrder;
    }

    public ExpenseEntry toDomain() {
        return new ExpenseEntry(
                id,
                description,
                amount,
                category,
                scope,
                paid,
                active,
                excludeInProjection,
                note
        );
    }

    public void applyUpdate(ExpenseEntry updated) {
        this.description = updated.description();
        this.amount = Money.scale(updated.amount());
        this.category = updated.category();
        this.scope = updated.scope();
        this.paid = updated.paid();
        this.active = updated.active();
        this.excludeInProjection = updated.excludeInProjection();
        this.note = updated.note();
    }

    public MonthlyBudgetJpaEntity getBudget() {
        return budget;
    }
}
