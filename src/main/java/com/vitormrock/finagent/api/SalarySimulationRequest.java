package com.vitormrock.finagent.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * DTO de entrada do simulador de aumento de salário futuro (POST /api/simulate/salary).
 */
public record SalarySimulationRequest(
        YearMonth yearMonth,

        @NotNull(message = "O novo salário simulado é obrigatório")
        @DecimalMin(value = "0.01", message = "O novo salário simulado deve ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal newUserSalary,

        @DecimalMin(value = "0.00", message = "A renda simulada da mãe não pode ser negativa")
        @Digits(integer = 10, fraction = 2, message = "O valor deve ter no máximo 10 dígitos inteiros e 2 casas decimais")
        BigDecimal newMotherCashIncome,

        Boolean removeBankDiscount,

        Boolean excludeInstallments
) {
}
