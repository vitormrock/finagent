package com.vitormrock.finagent.domain;

/**
 * Modo de divisão escolhido pela família na Casa em Dia:
 * - CAIXA_UNICO: soma todas as entradas, paga todas as contas e divide o saldo livre entre os moradores.
 * - SO_CONTAS_DA_CASA: cada morador mantém suas próprias entradas, racha apenas as contas "Da Casa"
 *   e contas marcadas com o nome de um morador descontam apenas da parte dele.
 */
public enum SplitMode {
    CAIXA_UNICO(
            "Caixa Único",
            "Soma todas as entradas, paga todas as contas e divide o saldo livre igualmente entre os moradores."
    ),
    SO_CONTAS_DA_CASA(
            "Só Contas da Casa",
            "Cada morador mantém suas próprias entradas, racha apenas as contas marcadas como 'Da Casa' e paga sozinho as contas no próprio nome."
    );

    private final String label;
    private final String description;

    SplitMode(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }
}
