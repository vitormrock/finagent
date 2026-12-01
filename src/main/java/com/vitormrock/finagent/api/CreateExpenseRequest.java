package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseScope;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * DTO de entrada para criação de nova despesa (POST /api/expenses).
 */
public record CreateExpenseRequest(
        YearMonth yearMonth,

        @NotBlank(message = "A descrição da despesa é obrigatória")
        @Size(max = 160, message = "A descrição deve ter no máximo 160 caracteres")
        String description,

        @NotNull(message = "O valor da despesa é obrigatório")
        @DecimalMin(value = "0.01", message = "O valor da despesa deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal amount,

        @NotNull(message = "A categoria da despesa é obrigatória")
        ExpenseCategory category,

        @NotNull(message = "O escopo de abatimento (UNIFIED, USER_SHARE ou MOTHER_SHARE) é obrigatório")
        ExpenseScope scope,

        Boolean paid,

        Boolean excludeInProjection,

        @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres")
        String note
) {
}
