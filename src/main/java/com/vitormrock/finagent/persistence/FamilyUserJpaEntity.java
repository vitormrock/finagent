package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyMember;
import com.vitormrock.finagent.domain.SplitMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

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

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "split_mode", length = 32, nullable = false)
    private SplitMode splitMode;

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
            Instant createdAt,
            SplitMode splitMode
    ) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.displayName = displayName;
        this.partnerName = partnerName == null ? "" : partnerName;
        this.unionTermsAccepted = unionTermsAccepted;
        this.unionTermsAcceptedAt = unionTermsAcceptedAt;
        this.createdAt = createdAt != null ? createdAt : Instant.now();
        this.splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;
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
                account.createdAt(),
                account.splitMode()
        );
    }

    public FamilyAccount toDomain(List<FamilyMember> members) {
        return new FamilyAccount(
                id,
                username,
                passwordHash,
                displayName,
                partnerName,
                unionTermsAccepted,
                unionTermsAcceptedAt,
                createdAt,
                splitMode,
                members
        );
    }

    public String getId() {
        return id;
    }

    public void setSplitMode(SplitMode splitMode) {
        this.splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;
    }

    public void syncNamesFromMembers(List<FamilyMember> members) {
        if (members != null && !members.isEmpty()) {
            this.displayName = members.getFirst().name();
            this.partnerName = members.size() >= 2 ? members.get(1).name() : "";
        }
    }
}
