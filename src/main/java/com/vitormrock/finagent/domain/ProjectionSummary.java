package com.vitormrock.finagent.domain;

import java.math.BigDecimal;

/**
 * Resumo da projeção financeira excluindo parcelas marcadas com excludeInProjection = true.
 */
public record ProjectionSummary(
        BigDecimal excludedInstallmentsTotal,
        BigDecimal projectedExpenses,
        BigDecimal projectedFreeBalance,
        BigDecimal projectedSplitEach,
        BigDecimal projectedUserShare,
        BigDecimal projectedMotherShare,
        BigDecimal monthlyGainPerPerson
) {
    public ProjectionSummary {
        excludedInstallmentsTotal = Money.scale(excludedInstallmentsTotal);
        projectedExpenses = Money.scale(projectedExpenses);
        projectedFreeBalance = Money.scale(projectedFreeBalance);
        projectedSplitEach = Money.scale(projectedSplitEach);
        projectedUserShare = Money.scale(projectedUserShare);
        projectedMotherShare = Money.scale(projectedMotherShare);
        monthlyGainPerPerson = Money.scale(monthlyGainPerPerson);
    }
}
