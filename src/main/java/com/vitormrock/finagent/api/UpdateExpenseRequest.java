package com.vitormrock.finagent.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * DTO de entrada para atualização parcial de despesa (PATCH /api/expenses/{id}).
 */
public record UpdateExpenseRequest(
        @DecimalMin(value = "0.00", message = "O valor da despesa não pode ser negativo")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal amount,

        Boolean paid,

        @Pattern(regexp = ".*\\S.*", message = "A descrição não pode estar em branco")
        @Size(max = 160, message = "A descrição deve ter no máximo 160 caracteres")
        String description,

        @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres")
        String note,

        Boolean excludeInProjection
) {
}
