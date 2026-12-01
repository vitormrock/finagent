package com.vitormrock.finagent.domain;

/**
 * Categoria da despesa. A categoria ALIMENTACAO possui cobertura prioritária pelo Vale Alimentação (VA).
 */
public enum ExpenseCategory {
    ALIMENTACAO(ExpenseGroup.ESSENTIALS),
    MORADIA_ESSENCIAIS(ExpenseGroup.ESSENTIALS),
    SAUDE_ROTINA(ExpenseGroup.HEALTH_AND_ROUTINE),
    COMPRAS_PARCELAMENTOS(ExpenseGroup.SHOPPING_AND_INSTALLMENTS);

    private final ExpenseGroup group;

    ExpenseCategory(ExpenseGroup group) {
        this.group = group;
    }

    public ExpenseGroup getGroup() {
        return group;
    }
}
