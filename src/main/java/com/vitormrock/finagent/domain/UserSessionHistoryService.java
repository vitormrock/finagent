package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gerencia a Lista Duplamente Encadeada de ações (Desfazer/Refazer) isolada por usuário autenticado.
 */
@Service
public class UserSessionHistoryService {

    private final Map<String, DoublyLinkedHistoryList<BudgetHistoryAction>> historiesByUser = new ConcurrentHashMap<>();

    public void recordAction(String userId, BudgetHistoryAction action) {
        getOrCreateList(userId).record(action);
    }

    public Optional<BudgetHistoryAction> popUndo(String userId) {
        return getOrCreateList(userId).undo();
    }

    public Optional<BudgetHistoryAction> popRedo(String userId) {
        return getOrCreateList(userId).redo();
    }

    public HistoryState getState(String userId) {
        DoublyLinkedHistoryList<BudgetHistoryAction> list = historiesByUser.get(userId);
        if (list == null) {
            return HistoryState.EMPTY;
        }
        String undoLabel = list.peekUndo().map(BudgetHistoryAction::undoLabel).orElse("");
        String redoLabel = list.peekRedo().map(BudgetHistoryAction::redoLabel).orElse("");
        return new HistoryState(list.canUndo(), list.canRedo(), undoLabel, redoLabel);
    }

    public void clearUserHistory(String userId) {
        DoublyLinkedHistoryList<BudgetHistoryAction> list = historiesByUser.remove(userId);
        if (list != null) {
            list.clear();
        }
    }

    private DoublyLinkedHistoryList<BudgetHistoryAction> getOrCreateList(String userId) {
        return historiesByUser.computeIfAbsent(userId, ignored -> new DoublyLinkedHistoryList<>());
    }
}
