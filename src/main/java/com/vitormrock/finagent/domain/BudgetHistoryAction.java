package com.vitormrock.finagent.domain;

import java.time.YearMonth;
import java.util.List;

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

    record FixedExpensesCopied(YearMonth yearMonth, List<ExpenseEntry> copiedExpenses) implements BudgetHistoryAction {
        public FixedExpensesCopied {
            copiedExpenses = copiedExpenses != null ? List.copyOf(copiedExpenses) : List.of();
        }

        @Override
        public String undoLabel() {
            return "Desfazer cópia de " + copiedExpenses.size() + " conta(s) fixa(s)";
        }

        @Override
        public String redoLabel() {
            return "Refazer cópia de " + copiedExpenses.size() + " conta(s) fixa(s)";
        }
    }

    record BatchItemsRegistered(
            YearMonth yearMonth,
            List<IncomeEntry> createdIncomes,
            List<ExpenseEntry> createdExpenses
    ) implements BudgetHistoryAction {
        public BatchItemsRegistered {
            createdIncomes = createdIncomes != null ? List.copyOf(createdIncomes) : List.of();
            createdExpenses = createdExpenses != null ? List.copyOf(createdExpenses) : List.of();
        }

        @Override
        public String undoLabel() {
            int total = createdIncomes.size() + createdExpenses.size();
            return "Desfazer lançamento em lote (" + total + " item(ns))";
        }

        @Override
        public String redoLabel() {
            int total = createdIncomes.size() + createdExpenses.size();
            return "Refazer lançamento em lote (" + total + " item(ns))";
        }
    }
}
