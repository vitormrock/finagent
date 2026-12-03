package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

/**
 * Relatório comparativo entre todos os meses cadastrados pela família (entradas,
 * contas pagas/pendentes e evolução da sobra real).
 */
public record MonthComparisonReport(
        SplitMode splitMode,
        List<FamilyMember> members,
        List<MonthComparisonItem> months,
        BigDecimal averageIncome,
        BigDecimal averageExpenses,
        BigDecimal averageFreeBalance,
        YearMonth bestMonth
) {
    public MonthComparisonReport {
        splitMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;
        members = members != null ? List.copyOf(members) : List.of();
        months = months != null ? List.copyOf(months) : List.of();
        averageIncome = Money.scale(averageIncome);
        averageExpenses = Money.scale(averageExpenses);
        averageFreeBalance = Money.scale(averageFreeBalance);
    }

    public record MonthComparisonItem(
            YearMonth yearMonth,
            BigDecimal totalIncome,
            BigDecimal totalExpenses,
            BigDecimal paidExpenses,
            BigDecimal pendingExpenses,
            int paidCount,
            int pendingCount,
            BigDecimal freeBalance,
            BigDecimal balanceDeltaFromPrevious,
            List<MemberShareSummary> memberShares
    ) {
        public MonthComparisonItem {
            Objects.requireNonNull(yearMonth, "YearMonth must not be null");
            totalIncome = Money.scale(totalIncome);
            totalExpenses = Money.scale(totalExpenses);
            paidExpenses = Money.scale(paidExpenses);
            pendingExpenses = Money.scale(pendingExpenses);
            freeBalance = Money.scale(freeBalance);
            balanceDeltaFromPrevious = balanceDeltaFromPrevious != null ? Money.scale(balanceDeltaFromPrevious) : null;
            memberShares = memberShares != null ? List.copyOf(memberShares) : List.of();
        }
    }
}
