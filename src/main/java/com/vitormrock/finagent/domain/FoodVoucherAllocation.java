package com.vitormrock.finagent.domain;

import java.math.BigDecimal;

/**
 * Resultado da regra do Vale Alimentação (VA):
 * O VA cobre prioritariamente despesas da categoria ALIMENTACAO; o excedente sai do caixa em dinheiro.
 */
public record FoodVoucherAllocation(
        BigDecimal voucherIncome,
        BigDecimal foodExpenses,
        BigDecimal coveredByVoucher,
        BigDecimal paidFromCash,
        BigDecimal remainingVoucher
) {
    public FoodVoucherAllocation {
        voucherIncome = Money.scale(voucherIncome);
        foodExpenses = Money.scale(foodExpenses);
        coveredByVoucher = Money.scale(coveredByVoucher);
        paidFromCash = Money.scale(paidFromCash);
        remainingVoucher = Money.scale(remainingVoucher);
    }
}
