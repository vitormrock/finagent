package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.MonthComparisonReport;
import com.vitormrock.finagent.domain.SplitMode;

import java.math.BigDecimal;
import java.util.List;

/**
 * DTO de resposta do comparativo histórico entre os meses cadastrados pela família.
 */
public record MonthComparisonResponse(
        SplitMode splitMode,
        String splitModeLabel,
        List<BudgetResponse.FamilyMemberDto> members,
        int monthsCount,
        BigDecimal averageIncome,
        BigDecimal averageExpenses,
        BigDecimal averageFreeBalance,
        String bestMonth,
        List<MonthComparisonItemDto> months
) {

    public record MonthComparisonItemDto(
            String yearMonth,
            BigDecimal totalIncome,
            BigDecimal totalExpenses,
            BigDecimal paidExpenses,
            BigDecimal pendingExpenses,
            int paidCount,
            int pendingCount,
            BigDecimal freeBalance,
            BigDecimal balanceDeltaFromPrevious,
            List<BudgetResponse.MemberShareDto> memberShares
    ) {
        public static MonthComparisonItemDto fromDomain(MonthComparisonReport.MonthComparisonItem item) {
            List<BudgetResponse.MemberShareDto> shares = item.memberShares().stream()
                    .map(BudgetResponse.MemberShareDto::fromDomain)
                    .toList();
            return new MonthComparisonItemDto(
                    item.yearMonth().toString(),
                    item.totalIncome(),
                    item.totalExpenses(),
                    item.paidExpenses(),
                    item.pendingExpenses(),
                    item.paidCount(),
                    item.pendingCount(),
                    item.freeBalance(),
                    item.balanceDeltaFromPrevious(),
                    shares
            );
        }
    }

    public static MonthComparisonResponse fromDomain(MonthComparisonReport report) {
        List<BudgetResponse.FamilyMemberDto> memberDtos = report.members().stream()
                .map(BudgetResponse.FamilyMemberDto::fromDomain)
                .toList();
        List<MonthComparisonItemDto> monthDtos = report.months().stream()
                .map(MonthComparisonItemDto::fromDomain)
                .toList();

        return new MonthComparisonResponse(
                report.splitMode(),
                report.splitMode().getLabel(),
                memberDtos,
                monthDtos.size(),
                report.averageIncome(),
                report.averageExpenses(),
                report.averageFreeBalance(),
                report.bestMonth() != null ? report.bestMonth().toString() : null,
                monthDtos
        );
    }
}
