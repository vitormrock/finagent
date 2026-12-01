package com.vitormrock.finagent.domain;

/**
 * Agrupamento visual e contábil de despesas conforme o protótipo oficial.
 */
public enum ExpenseGroup {
    ESSENTIALS("Moradia, Educação & Essenciais"),
    HEALTH_AND_ROUTINE("Saúde, Rotina & Assinaturas"),
    SHOPPING_AND_INSTALLMENTS("Compras & Parcelamentos");

    private final String label;

    ExpenseGroup(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
