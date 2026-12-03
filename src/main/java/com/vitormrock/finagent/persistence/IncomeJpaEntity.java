package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.Money;
import com.vitormrock.finagent.domain.PersonOwner;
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
@Table(name = "incomes")
public class IncomeJpaEntity {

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

    @Column(name = "original_amount", precision = 12, scale = 2)
    private BigDecimal originalAmount;

    @Column(name = "receipt_day")
    private Integer receiptDay;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "type", length = 32, nullable = false)
    private IncomeType type;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "owner", length = 32, nullable = false)
    private PersonOwner owner;

    @Column(name = "member_id", length = 64)
    private String memberId;

    @Column(name = "received", nullable = false)
    private boolean received;

    @Column(name = "note", length = 255, nullable = false)
    private String note;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    protected IncomeJpaEntity() {
    }

    public IncomeJpaEntity(
            String id,
            MonthlyBudgetJpaEntity budget,
            String description,
            BigDecimal amount,
            BigDecimal originalAmount,
            Integer receiptDay,
            IncomeType type,
            PersonOwner owner,
            String memberId,
            boolean received,
            String note,
            int sortOrder
    ) {
        this.id = id;
        this.budget = budget;
        this.description = description;
        this.amount = Money.scale(amount);
        this.originalAmount = originalAmount != null ? Money.scale(originalAmount) : null;
        this.receiptDay = receiptDay;
        this.type = type;
        this.owner = owner;
        this.memberId = memberId;
        this.received = received;
        this.note = note == null ? "" : note;
        this.sortOrder = sortOrder;
    }

    public IncomeEntry toDomain() {
        return new IncomeEntry(
                id,
                description,
                amount,
                originalAmount,
                receiptDay,
                type,
                owner,
                memberId,
                received,
                note
        );
    }

    public void applyUpdate(IncomeEntry updated) {
        this.description = updated.description();
        this.amount = Money.scale(updated.amount());
        this.originalAmount = updated.originalAmount() != null ? Money.scale(updated.originalAmount()) : null;
        this.receiptDay = updated.receiptDay();
        this.type = updated.type();
        this.owner = updated.owner();
        this.memberId = updated.memberId();
        this.received = updated.received();
        this.note = updated.note();
    }

    public MonthlyBudgetJpaEntity getBudget() {
        return budget;
    }
}
