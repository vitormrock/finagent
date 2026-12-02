package com.vitormrock.finagent.domain;

/**
 * Ouvinte de domínio notificado sempre que receitas ou despesas de um usuário sofrem mutação
 * (usado, por exemplo, para invalidar o cache de respostas do Consultor IA daquele usuário).
 */
@FunctionalInterface
public interface BudgetMutationListener {

    void onUserBudgetMutated(String userId);
}
