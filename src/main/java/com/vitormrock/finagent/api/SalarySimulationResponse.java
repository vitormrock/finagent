package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.SalaryAllocationPlan;
import com.vitormrock.finagent.domain.SalarySimulationResult;

import java.math.BigDecimal;

/**
 * DTO de resposta do simulador de aumento de salário com plano de alocação 50/30/20.
 */
public record SalarySimulationResponse(
        String yearMonth,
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
        Allocation503020Dto allocation503020
) {
    public record Allocation503020Dto(
            BigDecimal allocationBase,
            BigDecimal emergencyReserve50,
            BigDecimal emergencyReserveAnnual,
            BigDecimal goalsAndInstallments30,
            BigDecimal leisure20
    ) {
        public static Allocation503020Dto fromDomain(SalaryAllocationPlan plan) {
            return new Allocation503020Dto(
                    plan.allocationBase(),
                    plan.emergencyReserve50(),
                    plan.emergencyReserveAnnual(),
                    plan.goalsAndInstallments30(),
                    plan.leisure20()
            );
        }
    }

    public static SalarySimulationResponse fromDomain(SalarySimulationResult result) {
        return new SalarySimulationResponse(
                result.yearMonth().toString(),
                result.currentUserSalary(),
                result.simulatedUserSalary(),
                result.simulatedTotalIncome(),
                result.simulatedTotalExpenses(),
                result.currentFreeBalance(),
                result.simulatedFreeBalance(),
                result.currentUserShare(),
                result.simulatedUserShare(),
                result.simulatedMotherShare(),
                result.totalExtraGain(),
                result.userExtraGain(),
                Allocation503020Dto.fromDomain(result.allocation503020())
        );
    }
}
