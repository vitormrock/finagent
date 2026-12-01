package com.vitormrock.finagent.domain;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Resultado da simulação de compra ("Posso comprar?").
 */
public record PurchaseSimulationResult(
        YearMonth yearMonth,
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
    public PurchaseSimulationResult {
        Objects.requireNonNull(yearMonth, "YearMonth must not be null");
        Objects.requireNonNull(description, "Description must not be null");
        Objects.requireNonNull(scope, "ExpenseScope must not be null");
        Objects.requireNonNull(semaphore, "PurchaseSemaphore must not be null");
        Objects.requireNonNull(recommendation, "Recommendation must not be null");

        purchaseAmount = Money.scale(purchaseAmount);
        balanceBefore = Money.scale(balanceBefore);
        balanceAfter = Money.scale(balanceAfter);
        compromisedPercentage = Money.scale(compromisedPercentage);
        newFreeBalance = Money.scale(newFreeBalance);
        newUserShare = Money.scale(newUserShare);
        newMotherShare = Money.scale(newMotherShare);
    }
}
