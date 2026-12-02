package com.vitormrock.finagent.domain;

import java.time.YearMonth;

/**
 * Ações reversíveis registradas na Lista Duplamente Encadeada da sessão do usuário.
 */
public sealed interface BudgetHistoryAction {

    YearMonth yearMonth();

    String undoLabel();

    String redoLabel();

    record ExpenseCreated(YearMonth yearMonth, ExpenseEntry created) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Desfazer inclusão de " + created.description();
        }

        @Override
        public String redoLabel() {
            return "Refazer inclusão de " + created.description();
        }
    }

    record ExpenseUpdated(YearMonth yearMonth, ExpenseEntry before, ExpenseEntry after) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Desfazer alteração em " + after.description();
        }

        @Override
        public String redoLabel() {
            return "Refazer alteração em " + after.description();
        }
    }

    record ExpenseDeleted(YearMonth yearMonth, ExpenseEntry deleted) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Restaurar " + deleted.description();
        }

        @Override
        public String redoLabel() {
            return "Remover novamente " + deleted.description();
        }
    }

    record IncomeCreated(YearMonth yearMonth, IncomeEntry created) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Desfazer inclusão de " + created.description();
        }

        @Override
        public String redoLabel() {
            return "Refazer inclusão de " + created.description();
        }
    }

    record IncomeUpdated(YearMonth yearMonth, IncomeEntry before, IncomeEntry after) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Desfazer alteração em " + after.description();
        }

        @Override
        public String redoLabel() {
            return "Refazer alteração em " + after.description();
        }
    }

    record IncomeDeleted(YearMonth yearMonth, IncomeEntry deleted) implements BudgetHistoryAction {
        @Override
        public String undoLabel() {
            return "Restaurar " + deleted.description();
        }

        @Override
        public String redoLabel() {
            return "Remover novamente " + deleted.description();
        }
    }
}
