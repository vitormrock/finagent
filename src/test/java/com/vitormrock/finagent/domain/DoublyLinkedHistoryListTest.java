package com.vitormrock.finagent.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DoublyLinkedHistoryListTest {

    @Test
    @DisplayName("Lista Duplamente Encadeada: deve manter ponteiros prev/next íntegros em undo e redo sequenciais")
    void shouldNavigateBackwardAndForwardMaintainingBidirectionalLinks() {
        DoublyLinkedHistoryList<String> history = new DoublyLinkedHistoryList<>();

        assertFalse(history.canUndo());
        assertFalse(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());

        history.record("Criar Salário R$ 3000");
        history.record("Criar Luz R$ 200");
        history.record("Editar Luz R$ 185,50");

        assertEquals(3, history.size());
        assertTrue(history.canUndo());
        assertFalse(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());

        assertEquals(Optional.of("Editar Luz R$ 185,50"), history.undo());
        assertTrue(history.canUndo());
        assertTrue(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());

        assertEquals(Optional.of("Criar Luz R$ 200"), history.undo());
        assertEquals(Optional.of("Criar Salário R$ 3000"), history.undo());

        // Cursor chegou antes do head: tudo foi desfeito, mas toda a cadeia pode ser refeita
        assertFalse(history.canUndo());
        assertEquals(Optional.empty(), history.undo());
        assertTrue(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());

        assertEquals(Optional.of("Criar Salário R$ 3000"), history.redo());
        assertEquals(Optional.of("Criar Luz R$ 200"), history.redo());
        assertEquals(Optional.of("Editar Luz R$ 185,50"), history.redo());
        assertFalse(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());
    }

    @Test
    @DisplayName("Lista Duplamente Encadeada: gravar nova ação após undo deve descartar o ramo futuro (redo)")
    void shouldTruncateForwardRedoChainWhenRecordingAfterUndo() {
        DoublyLinkedHistoryList<String> history = new DoublyLinkedHistoryList<>();

        history.record("A1");
        history.record("A2");
        history.record("A3");

        assertEquals(Optional.of("A3"), history.undo());
        assertEquals(Optional.of("A2"), history.undo());
        assertTrue(history.canRedo());

        // Nova ação A4 após A1 deve cortar A2 e A3
        history.record("A4");
        assertEquals(2, history.size());
        assertFalse(history.canRedo());
        assertTrue(history.hasValidBidirectionalLinks());
        assertEquals(Optional.of("A4"), history.undo());
        assertEquals(Optional.of("A1"), history.undo());
        assertFalse(history.canUndo());
    }

    @Test
    @DisplayName("Lista Duplamente Encadeada: deve remover o nó mais antigo (head) ao atingir capacidade máxima")
    void shouldEvictOldestHeadWhenExceedingMaxCapacity() {
        DoublyLinkedHistoryList<String> history = new DoublyLinkedHistoryList<>(3);

        history.record("Passo 1");
        history.record("Passo 2");
        history.record("Passo 3");
        history.record("Passo 4");

        assertEquals(3, history.size());
        assertTrue(history.hasValidBidirectionalLinks());
        assertEquals(Optional.of("Passo 4"), history.undo());
        assertEquals(Optional.of("Passo 3"), history.undo());
        assertEquals(Optional.of("Passo 2"), history.undo());
        assertEquals(Optional.empty(), history.undo());
    }
}
