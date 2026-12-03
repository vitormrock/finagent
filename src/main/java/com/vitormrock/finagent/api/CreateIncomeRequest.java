package com.vitormrock.finagent.api;

import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.PersonOwner;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * DTO de entrada para criação de nova entrada financeira (POST /api/incomes),
 * permitindo associar a um morador específico (memberId) ou à opção "Da Casa" ("HOUSE").
 */
public record CreateIncomeRequest(
        YearMonth yearMonth,

        @NotBlank(message = "A descrição da entrada é obrigatória")
        @Size(max = 160, message = "A descrição deve ter no máximo 160 caracteres")
        String description,

        @NotNull(message = "O valor da entrada é obrigatório")
        @DecimalMin(value = "0.01", message = "O valor da entrada deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal amount,

        IncomeType type,

        PersonOwner owner,

        @Size(max = 64, message = "O identificador do morador é inválido")
        String memberId,

        @Min(value = 1, message = "O dia de recebimento deve ser entre 1 e 31")
        @Max(value = 31, message = "O dia de recebimento deve ser entre 1 e 31")
        Integer receiptDay,

        Boolean received,

        @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres")
        String note
) {
}
