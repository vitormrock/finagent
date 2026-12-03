package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseGroup;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.FamilyMember;
import com.vitormrock.finagent.domain.FoodVoucherAllocation;
import com.vitormrock.finagent.domain.HistoryState;
import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.MemberShareSummary;
import com.vitormrock.finagent.domain.PersonOwner;
import com.vitormrock.finagent.domain.ProjectionSummary;
import com.vitormrock.finagent.domain.SplitMode;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO de resposta do contrato GET /api/budget/{yearMonth}, incluindo moradores dinâmicos,
 * modo de divisão escolhido, resumo individual por morador e estado de Desfazer/Refazer.
 */
public record BudgetResponse(
        String yearMonth,
        String displayName,
        String partnerName,
        SplitMode splitMode,
        String splitModeLabel,
        String splitModeDescription,
        List<FamilyMemberDto> members,
        List<MemberShareDto> memberShares,
        List<IncomeItemDto> incomes,
        List<ExpenseItemDto> expenses,
        TotalsDto totals,
        FoodVoucherDto foodVoucher,
        SplitDto split,
        ProjectionDto projection,
        HistoryDto history
) {

    public record FamilyMemberDto(
            String id,
            String name,
            int sortOrder
    ) {
        public static FamilyMemberDto fromDomain(FamilyMember member) {
            return new FamilyMemberDto(member.id(), member.name(), member.sortOrder());
        }
    }

    public record MemberShareDto(
            String memberId,
            String memberName,
            BigDecimal sharePercentage,
            BigDecimal ownIncome,
            BigDecimal houseExpenseShare,
            BigDecimal personalExpenses,
            BigDecimal remainingBalance
    ) {
        public static MemberShareDto fromDomain(MemberShareSummary summary) {
            return new MemberShareDto(
                    summary.memberId(),
                    summary.memberName(),
                    summary.sharePercentage(),
                    summary.ownIncome(),
                    summary.houseExpenseShare(),
                    summary.personalExpenses(),
                    summary.remainingBalance()
            );
        }
    }

    public record IncomeItemDto(
            String id,
            String description,
            BigDecimal amount,
            BigDecimal originalAmount,
            Integer receiptDay,
            IncomeType type,
            PersonOwner owner,
            String memberId,
            String memberLabel,
            boolean received,
            String note
    ) {
        public static IncomeItemDto fromDomain(IncomeEntry entry, Map<String, String> memberNames) {
            String resolvedLabel = entry.memberId() != null
                    ? memberNames.getOrDefault(entry.memberId(), FamilyAccount.HOUSE_SHARED_LABEL)
                    : FamilyAccount.HOUSE_SHARED_LABEL;
            return new IncomeItemDto(
                    entry.id(),
                    entry.description(),
                    entry.amount(),
                    entry.originalAmount(),
                    entry.receiptDay(),
                    entry.type(),
                    entry.owner(),
                    entry.memberId(),
                    resolvedLabel,
                    entry.received(),
                    entry.note()
            );
        }
    }

    public record ExpenseItemDto(
            String id,
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseGroup group,
            String groupLabel,
            ExpenseScope scope,
            String memberId,
            String memberLabel,
            Integer dueDay,
            boolean recurring,
            boolean paid,
            boolean excludeInProjection,
            String note
    ) {
        public static ExpenseItemDto fromDomain(ExpenseEntry entry, Map<String, String> memberNames) {
            String resolvedLabel = entry.memberId() != null
                    ? memberNames.getOrDefault(entry.memberId(), FamilyAccount.HOUSE_SHARED_LABEL)
                    : FamilyAccount.HOUSE_SHARED_LABEL;
            return new ExpenseItemDto(
                    entry.id(),
                    entry.description(),
                    entry.amount(),
                    entry.category(),
                    entry.category().getGroup(),
                    entry.category().getGroup().getLabel(),
                    entry.scope(),
                    entry.memberId(),
                    resolvedLabel,
                    entry.dueDay(),
                    entry.recurring(),
                    entry.paid(),
                    entry.excludeInProjection(),
                    entry.note()
            );
        }
    }

    public record TotalsDto(
            BigDecimal cashIncome,
            BigDecimal foodVoucherIncome,
            BigDecimal totalIncome,
            BigDecimal totalExpenses,
            BigDecimal cashExpenses,
            BigDecimal freeBalance,
            BigDecimal freeCashBalance,
            BigDecimal commitmentPercentage,
            Map<String, BigDecimal> subtotalsByGroup
    ) {
        public static TotalsDto fromDomain(BudgetScenarioResult current) {
            Map<String, BigDecimal> groupMap = new LinkedHashMap<>();
            current.subtotalsByGroup().forEach((group, subtotal) -> groupMap.put(group.name(), subtotal));
            return new TotalsDto(
                    current.cashIncome(),
                    current.foodVoucherIncome(),
                    current.totalIncome(),
                    current.totalExpenses(),
                    current.cashExpenses(),
                    current.freeBalance(),
                    current.freeCashBalance(),
                    current.commitmentPercentage(),
                    groupMap
            );
        }
    }

    public record FoodVoucherDto(
            BigDecimal voucherIncome,
            BigDecimal foodExpenses,
            BigDecimal coveredByVoucher,
            BigDecimal paidFromCash,
            BigDecimal remainingVoucher
    ) {
        public static FoodVoucherDto fromDomain(FoodVoucherAllocation allocation) {
            return new FoodVoucherDto(
                    allocation.voucherIncome(),
                    allocation.foodExpenses(),
                    allocation.coveredByVoucher(),
                    allocation.paidFromCash(),
                    allocation.remainingVoucher()
            );
        }
    }

    public record SplitDto(
            BigDecimal splitEach,
            BigDecimal userShare,
            BigDecimal motherShare
    ) {
        public static SplitDto fromDomain(BudgetScenarioResult current) {
            return new SplitDto(
                    current.splitEach(),
                    current.userShare(),
                    current.motherShare()
            );
        }
    }

    public record ProjectionDto(
            BigDecimal excludedInstallmentsTotal,
            BigDecimal projectedExpenses,
            BigDecimal projectedFreeBalance,
            BigDecimal projectedSplitEach,
            BigDecimal projectedUserShare,
            BigDecimal projectedMotherShare,
            BigDecimal monthlyGainPerPerson,
            List<MemberShareDto> projectedMemberShares
    ) {
        public static ProjectionDto fromDomain(ProjectionSummary projection) {
            List<MemberShareDto> shares = projection.projectedMemberShares().stream()
                    .map(MemberShareDto::fromDomain)
                    .toList();
            return new ProjectionDto(
                    projection.excludedInstallmentsTotal(),
                    projection.projectedExpenses(),
                    projection.projectedFreeBalance(),
                    projection.projectedSplitEach(),
                    projection.projectedUserShare(),
                    projection.projectedMotherShare(),
                    projection.monthlyGainPerPerson(),
                    shares
            );
        }
    }

    public record HistoryDto(
            boolean canUndo,
            boolean canRedo,
            String undoLabel,
            String redoLabel
    ) {
        public static HistoryDto fromDomain(HistoryState state) {
            return new HistoryDto(
                    state.canUndo(),
                    state.canRedo(),
                    state.undoLabel(),
                    state.redoLabel()
            );
        }
    }

    public static BudgetResponse fromDomain(BudgetOverview overview) {
        BudgetCalculationReport report = overview.report();
        BudgetScenarioResult current = report.current();

        Map<String, String> memberNames = new LinkedHashMap<>();
        for (FamilyMember member : overview.members()) {
            memberNames.put(member.id(), member.name());
        }

        List<FamilyMemberDto> memberDtos = overview.members().stream()
                .map(FamilyMemberDto::fromDomain)
                .toList();

        List<MemberShareDto> shareDtos = current.memberShares().stream()
                .map(MemberShareDto::fromDomain)
                .toList();

        List<IncomeItemDto> incomeItems = overview.budget().incomes().stream()
                .map(item -> IncomeItemDto.fromDomain(item, memberNames))
                .toList();

        List<ExpenseItemDto> expenseItems = overview.budget().expenses().stream()
                .filter(ExpenseEntry::active)
                .map(item -> ExpenseItemDto.fromDomain(item, memberNames))
                .toList();

        return new BudgetResponse(
                overview.budget().yearMonth().toString(),
                overview.displayName(),
                overview.partnerName(),
                overview.splitMode(),
                overview.splitMode().getLabel(),
                overview.splitMode().getDescription(),
                memberDtos,
                shareDtos,
                incomeItems,
                expenseItems,
                TotalsDto.fromDomain(current),
                FoodVoucherDto.fromDomain(current.foodVoucher()),
                SplitDto.fromDomain(current),
                ProjectionDto.fromDomain(report.projection()),
                HistoryDto.fromDomain(overview.history())
        );
    }
}
