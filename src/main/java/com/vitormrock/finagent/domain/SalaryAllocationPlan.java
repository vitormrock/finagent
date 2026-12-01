package com.vitormrock.finagent.domain;

import java.math.BigDecimal;

/**
 * Sugestão de alocação 50/30/20 sobre a sobra extra mensal gerada por aumento salarial.
 */
public record SalaryAllocationPlan(
        BigDecimal allocationBase,
        BigDecimal emergencyReserve50,
        BigDecimal emergencyReserveAnnual,
        BigDecimal goalsAndInstallments30,
        BigDecimal leisure20
) {
    public SalaryAllocationPlan {
        allocationBase = Money.scale(allocationBase);
        emergencyReserve50 = Money.scale(emergencyReserve50);
        emergencyReserveAnnual = Money.scale(emergencyReserveAnnual);
        goalsAndInstallments30 = Money.scale(goalsAndInstallments30);
        leisure20 = Money.scale(leisure20);
    }
}
