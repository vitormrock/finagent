package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.ExpenseScope;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * DTO de entrada do simulador de compras ("Posso comprar?" — POST /api/simulate/purchase).
 */
public record PurchaseSimulationRequest(
        YearMonth yearMonth,

        @Size(max = 160, message = "A descrição deve ter no máximo 160 caracteres")
        String description,

        @NotNull(message = "O valor da compra é obrigatório")
        @DecimalMin(value = "0.01", message = "O valor da compra deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal amount,

        ExpenseScope scope
) {
}
