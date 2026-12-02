package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.BudgetCalculationReport;
import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetScenarioResult;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseGroup;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.FoodVoucherAllocation;
import com.vitormrock.finagent.domain.HistoryState;
import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.PersonOwner;
import com.vitormrock.finagent.domain.ProjectionSummary;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTO de resposta do contrato GET /api/budget/{yearMonth}, incluindo nomes da família
 * e estado atual de Desfazer/Refazer (Lista Duplamente Encadeada).
 */
public record BudgetResponse(
        String yearMonth,
        String displayName,
        String partnerName,
        List<IncomeItemDto> incomes,
        List<ExpenseItemDto> expenses,
        TotalsDto totals,
        FoodVoucherDto foodVoucher,
        SplitDto split,
        ProjectionDto projection,
        HistoryDto history
) {

    public record IncomeItemDto(
            String id,
            String description,
            BigDecimal amount,
            BigDecimal originalAmount,
            Integer receiptDay,
            IncomeType type,
            PersonOwner owner,
            boolean received,
            String note
    ) {
        public static IncomeItemDto fromDomain(IncomeEntry entry) {
            return new IncomeItemDto(
                    entry.id(),
                    entry.description(),
                    entry.amount(),
                    entry.originalAmount(),
                    entry.receiptDay(),
                    entry.type(),
                    entry.owner(),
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
            boolean paid,
            boolean excludeInProjection,
            String note
    ) {
        public static ExpenseItemDto fromDomain(ExpenseEntry entry) {
            return new ExpenseItemDto(
                    entry.id(),
                    entry.description(),
                    entry.amount(),
                    entry.category(),
                    entry.category().getGroup(),
                    entry.category().getGroup().getLabel(),
                    entry.scope(),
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
            BigDecimal monthlyGainPerPerson
    ) {
        public static ProjectionDto fromDomain(ProjectionSummary projection) {
            return new ProjectionDto(
                    projection.excludedInstallmentsTotal(),
                    projection.projectedExpenses(),
                    projection.projectedFreeBalance(),
                    projection.projectedSplitEach(),
                    projection.projectedUserShare(),
                    projection.projectedMotherShare(),
                    projection.monthlyGainPerPerson()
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

        List<IncomeItemDto> incomeItems = overview.budget().incomes().stream()
                .map(IncomeItemDto::fromDomain)
                .toList();

        List<ExpenseItemDto> expenseItems = overview.budget().expenses().stream()
                .filter(ExpenseEntry::active)
                .map(ExpenseItemDto::fromDomain)
                .toList();

        return new BudgetResponse(
                overview.budget().yearMonth().toString(),
                overview.displayName(),
                overview.partnerName(),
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
