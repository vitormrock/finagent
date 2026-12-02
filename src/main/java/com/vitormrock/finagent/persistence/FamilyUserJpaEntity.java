package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.FamilyAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "family_users")
public class FamilyUserJpaEntity {

    @Id
    @Column(name = "id", length = 64, nullable = false)
    private String id;

    @Column(name = "username", length = 80, nullable = false, unique = true)
    private String username;

    @Column(name = "password_hash", length = 255, nullable = false)
    private String passwordHash;

    @Column(name = "display_name", length = 100, nullable = false)
    private String displayName;

    @Column(name = "partner_name", length = 100, nullable = false)
    private String partnerName;

    @Column(name = "union_terms_accepted", nullable = false)
    private boolean unionTermsAccepted;

    @Column(name = "union_terms_accepted_at")
    private Instant unionTermsAcceptedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected FamilyUserJpaEntity() {
    }

    public FamilyUserJpaEntity(
            String id,
            String username,
            String passwordHash,
            String displayName,
            String partnerName,
            boolean unionTermsAccepted,
            Instant unionTermsAcceptedAt,
            Instant createdAt
    ) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.partnerName = partnerName;
        this.unionTermsAccepted = unionTermsAccepted;
        this.unionTermsAcceptedAt = unionTermsAcceptedAt;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public static FamilyUserJpaEntity fromDomain(FamilyAccount account) {
        return new FamilyUserJpaEntity(
                account.id(),
                account.username(),
                account.passwordHash(),
                account.displayName(),
                account.partnerName(),
                account.unionTermsAccepted(),
                account.unionTermsAcceptedAt(),
                account.createdAt()
        );
    }

    public FamilyAccount toDomain() {
        return new FamilyAccount(
                id,
                username,
                passwordHash,
                displayName,
                partnerName,
                unionTermsAccepted,
                unionTermsAcceptedAt,
                createdAt
        );
    }

    public String getId() {
        return id;
    }
}
