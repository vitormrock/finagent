package com.vitormrock.finagent.domain;

/**
 * Estado atual dos ponteiros de Desfazer/Refazer da Lista Duplamente Encadeada do usuário.
 */
public record HistoryState(
        boolean canUndo,
        boolean canRedo,
        String undoLabel,
        String redoLabel
) {
    public static final HistoryState EMPTY = new HistoryState(false, false, "", "");
}
