package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.PurchaseSemaphore;
import com.vitormrock.finagent.domain.PurchaseSimulationResult;

import java.math.BigDecimal;

/**
 * DTO de resposta do simulador de compras ("Posso comprar?").
 */
public record PurchaseSimulationResponse(
        String yearMonth,
        String description,
        BigDecimal purchaseAmount,
        ExpenseScope scope,
        PurchaseSemaphore semaphore,
        BigDecimal balanceBefore,
        BigDecimal balanceAfter,
        BigDecimal compromisedPercentage,
        BigDecimal newFreeBalance,
        BigDecimal newUserShare,
        BigDecimal newMotherShare,
        String recommendation
) {
    public static PurchaseSimulationResponse fromDomain(PurchaseSimulationResult result) {
        return new PurchaseSimulationResponse(
                result.yearMonth().toString(),
                result.description(),
                result.purchaseAmount(),
                result.scope(),
                result.semaphore(),
                result.balanceBefore(),
                result.balanceAfter(),
                result.compromisedPercentage(),
                result.newFreeBalance(),
                result.newUserShare(),
                result.newMotherShare(),
                result.recommendation()
        );
    }
}
