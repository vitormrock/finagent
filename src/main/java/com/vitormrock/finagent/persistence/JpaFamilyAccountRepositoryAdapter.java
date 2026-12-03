package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyAccountRepository;
import com.vitormrock.finagent.domain.FamilyMember;
import com.vitormrock.finagent.domain.ResourceNotFoundException;
import com.vitormrock.finagent.domain.SplitMode;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaFamilyAccountRepositoryAdapter implements FamilyAccountRepository {

    private final SpringDataFamilyUserRepository userJpaRepository;
    private final SpringDataFamilyMemberRepository memberJpaRepository;
    private final SpringDataIncomeRepository incomeJpaRepository;
    private final SpringDataExpenseRepository expenseJpaRepository;

    public JpaFamilyAccountRepositoryAdapter(
            SpringDataFamilyUserRepository userJpaRepository,
            SpringDataFamilyMemberRepository memberJpaRepository,
            SpringDataIncomeRepository incomeJpaRepository,
            SpringDataExpenseRepository expenseJpaRepository
    ) {
        this.userJpaRepository = userJpaRepository;
        this.memberJpaRepository = memberJpaRepository;
        this.incomeJpaRepository = incomeJpaRepository;
        this.expenseJpaRepository = expenseJpaRepository;
    }

    @Override
    public Optional<FamilyAccount> findByUsername(String username) {
        return userJpaRepository.findByUsername(username).map(this::toDomainWithMembers);
    }

    @Override
    public Optional<FamilyAccount> findById(String id) {
        return userJpaRepository.findById(id).map(this::toDomainWithMembers);
    }

    @Override
    public boolean existsByUsername(String username) {
        return userJpaRepository.existsByUsername(username);
    }

    @Override
    public FamilyAccount save(FamilyAccount account) {
        FamilyUserJpaEntity savedUser = userJpaRepository.saveAndFlush(FamilyUserJpaEntity.fromDomain(account));

        List<FamilyMemberJpaEntity> existingMembers = memberJpaRepository
                .findByUserIdAndActiveTrueOrderBySortOrderAscIdAsc(savedUser.getId());

        if (existingMembers.isEmpty() && !account.members().isEmpty()) {
            List<FamilyMemberJpaEntity> toSave = new ArrayList<>();
            for (FamilyMember member : account.members()) {
                toSave.add(new FamilyMemberJpaEntity(
                        member.id(),
                        savedUser,
                        member.name(),
                        member.sortOrder(),
                        member.active(),
                        Instant.now()
                ));
            }
            memberJpaRepository.saveAllAndFlush(toSave);
        }

        return toDomainWithMembers(savedUser);
    }

    @Override
    public FamilyAccount addMember(String userId, FamilyMember member) {
        FamilyUserJpaEntity user = userJpaRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", userId));

        FamilyMemberJpaEntity entity = new FamilyMemberJpaEntity(
                member.id(),
                user,
                member.name(),
                member.sortOrder(),
                true,
                Instant.now()
        );
        memberJpaRepository.saveAndFlush(entity);

        List<FamilyMember> updatedMembers = loadMembers(userId);
        user.syncNamesFromMembers(updatedMembers);
        userJpaRepository.saveAndFlush(user);
        return user.toDomain(updatedMembers);
    }

    @Override
    public FamilyAccount removeMember(String userId, String memberId) {
        FamilyUserJpaEntity user = userJpaRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", userId));

        FamilyMemberJpaEntity memberEntity = memberJpaRepository.findByIdAndUserId(memberId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Morador", memberId));

        // Desvincula entradas e despesas do morador removido (passam a ser "Da Casa")
        incomeJpaRepository.clearMemberReferenceForUser(memberId, userId);
        expenseJpaRepository.clearMemberReferenceForUser(memberId, userId);

        memberJpaRepository.delete(memberEntity);
        memberJpaRepository.flush();

        FamilyUserJpaEntity reloadedUser = userJpaRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", userId));
        List<FamilyMember> remainingMembers = loadMembers(userId);
        reloadedUser.syncNamesFromMembers(remainingMembers);
        userJpaRepository.saveAndFlush(reloadedUser);
        return reloadedUser.toDomain(remainingMembers);
    }

    @Override
    public FamilyAccount updateSplitMode(String userId, SplitMode splitMode) {
        FamilyUserJpaEntity user = userJpaRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Conta familiar", userId));
        user.setSplitMode(splitMode);
        FamilyUserJpaEntity saved = userJpaRepository.saveAndFlush(user);
        return toDomainWithMembers(saved);
    }

    private FamilyAccount toDomainWithMembers(FamilyUserJpaEntity user) {
        List<FamilyMember> members = loadMembers(user.getId());
        return user.toDomain(members);
    }

    private List<FamilyMember> loadMembers(String userId) {
        return memberJpaRepository.findByUserIdAndActiveTrueOrderBySortOrderAscIdAsc(userId)
                .stream()
                .map(FamilyMemberJpaEntity::toDomain)
                .toList();
    }
}
