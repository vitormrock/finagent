package com.vitormrock.finagent.domain;

import java.time.YearMonth;

/**
 * Exceção lançada quando não há orçamento cadastrado para o ano-mês solicitado.
 */
public class BudgetNotFoundException extends RuntimeException {

    private final YearMonth yearMonth;

    public BudgetNotFoundException(YearMonth yearMonth) {
        super("Orçamento não encontrado para o período: " + yearMonth);
        this.yearMonth = yearMonth;
    }

    public YearMonth getYearMonth() {
        return yearMonth;
    }
}
