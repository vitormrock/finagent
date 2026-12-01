package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Resultado da simulação de aumento salarial futuro e divisão da nova sobra.
 */
public record SalarySimulationResult(
        YearMonth yearMonth,
        BigDecimal currentUserSalary,
        BigDecimal simulatedUserSalary,
        BigDecimal simulatedTotalIncome,
        BigDecimal simulatedTotalExpenses,
        BigDecimal currentFreeBalance,
        BigDecimal simulatedFreeBalance,
        BigDecimal currentUserShare,
        BigDecimal simulatedUserShare,
        BigDecimal simulatedMotherShare,
        BigDecimal totalExtraGain,
        BigDecimal userExtraGain,
        SalaryAllocationPlan allocation503020
) {
    public SalarySimulationResult {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(allocation503020, "SalaryAllocationPlan must not be null");

        currentUserSalary = Money.scale(currentUserSalary);
        simulatedUserSalary = Money.scale(simulatedUserSalary);
        simulatedTotalIncome = Money.scale(simulatedTotalIncome);
        simulatedTotalExpenses = Money.scale(simulatedTotalExpenses);
        currentFreeBalance = Money.scale(currentFreeBalance);
        simulatedFreeBalance = Money.scale(simulatedFreeBalance);
        currentUserShare = Money.scale(currentUserShare);
        simulatedUserShare = Money.scale(simulatedUserShare);
        simulatedMotherShare = Money.scale(simulatedMotherShare);
        totalExtraGain = Money.scale(totalExtraGain);
        userExtraGain = Money.scale(userExtraGain);
    }
}
