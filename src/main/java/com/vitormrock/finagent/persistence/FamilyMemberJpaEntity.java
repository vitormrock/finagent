package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.FamilyMember;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "family_members")
public class FamilyMemberJpaEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private FamilyUserJpaEntity user;

    @Column(name = "name", length = 100, nullable = false)
    private String name;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FamilyMemberJpaEntity() {
    }

    public FamilyMemberJpaEntity(
            String id,
            FamilyUserJpaEntity user,
            String name,
            int sortOrder,
            boolean active,
            Instant createdAt
    ) {
        this.id = id;
        this.user = user;
        this.name = name;
        this.sortOrder = sortOrder;
        this.active = active;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public FamilyMember toDomain() {
        return new FamilyMember(id, name, sortOrder, active);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
