package com.vitormrock.finagent.domain;

import java.util.Objects;
import java.util.Optional;

/**
 * Estrutura de dados de Lista Duplamente Encadeada (nós com ponteiros prev e next)
 * para gerenciamento limpo e determinístico de Desfazer (undo) e Refazer (redo).
 */
public class DoublyLinkedHistoryList<T> {

    static final class Node<T> {
        private final T value;
        private Node<T> prev;
        private Node<T> next;

        Node(T value) {
            this.value = Objects.requireNonNull(value, "History node value must not be null");
        }
    }

    public static final int DEFAULT_MAX_CAPACITY = 50;

    private final int maxCapacity;
    private Node<T> head;
    private Node<T> tail;
    private Node<T> cursor;
    private int size;

    public DoublyLinkedHistoryList() {
        this(DEFAULT_MAX_CAPACITY);
    }

    public DoublyLinkedHistoryList(int maxCapacity) {
        if (maxCapacity <= 0) {
            throw new IllegalArgumentException("Max capacity must be positive");
        }
        this.maxCapacity = maxCapacity;
    }

    /**
     * Registra uma nova ação após o cursor atual, descartando qualquer cadeia futura de redo.
     */
    public synchronized void record(T action) {
        Objects.requireNonNull(action, "Action must not be null");

        if (cursor == null) {
            // Todas as ações anteriores haviam sido desfeitas ou a lista estava vazia
            head = null;
            tail = null;
            size = 0;
        } else if (cursor.next != null) {
            // Descarta o ramo futuro (redo) cortando os ponteiros duplos após o cursor
            int removedCount = 0;
            Node<T> orphan = cursor.next;
            while (orphan != null) {
                Node<T> nextOrphan = orphan.next;
                orphan.prev = null;
                orphan.next = null;
                orphan = nextOrphan;
                removedCount++;
            }
            cursor.next = null;
            tail = cursor;
            size -= removedCount;
        }

        Node<T> newNode = new Node<>(action);
        if (tail == null) {
            head = newNode;
            tail = newNode;
        } else {
            newNode.prev = tail;
            tail.next = newNode;
            tail = newNode;
        }
        cursor = newNode;
        size++;

        if (size > maxCapacity && head != null) {
            Node<T> oldHead = head;
            head = oldHead.next;
            if (head != null) {
                head.prev = null;
            } else {
                tail = null;
                cursor = null;
            }
            oldHead.next = null;
            size--;
        }
    }

    public synchronized boolean canUndo() {
        return cursor != null;
    }

    public synchronized boolean canRedo() {
        if (head == null) {
            return false;
        }
        return cursor == null || cursor.next != null;
    }

    /**
     * Move o cursor para o nó anterior (prev) e retorna a ação que deve ser revertida.
     */
    public synchronized Optional<T> undo() {
        if (cursor == null) {
            return Optional.empty();
        }
        T target = cursor.value;
        cursor = cursor.prev;
        return Optional.of(target);
    }

    /**
     * Avança o cursor para o próximo nó (next) e retorna a ação que deve ser reaplicada.
     */
    public synchronized Optional<T> redo() {
        if (!canRedo()) {
            return Optional.empty();
        }
        cursor = (cursor == null) ? head : cursor.next;
        return Optional.of(cursor.value);
    }

    public synchronized Optional<T> peekUndo() {
        return cursor != null ? Optional.of(cursor.value) : Optional.empty();
    }

    public synchronized Optional<T> peekRedo() {
        if (!canRedo()) {
            return Optional.empty();
        }
        Node<T> nextNode = (cursor == null) ? head : cursor.next;
        return Optional.of(nextNode.value);
    }

    public synchronized int size() {
        return size;
    }

    public synchronized void clear() {
        Node<T> current = head;
        while (current != null) {
            Node<T> next = current.next;
            current.prev = null;
            current.next = null;
            current = next;
        }
        head = null;
        tail = null;
        cursor = null;
        size = 0;
    }

    /**
     * Método auxiliar de verificação estrutural para testes unitários: garante integridade
     * dos ponteiros anterior (prev) e próximo (next) de ponta a ponta.
     */
    synchronized boolean hasValidBidirectionalLinks() {
        if (head == null && tail == null && cursor == null && size == 0) {
            return true;
        }
        if (head == null || tail == null || head.prev != null || tail.next != null) {
            return false;
        }
        int counted = 0;
        Node<T> node = head;
        while (node != null) {
            counted++;
            if (node.next != null && node.next.prev != node) {
                return false;
            }
            if (node.next == null && node != tail) {
                return false;
            }
            node = node.next;
        }
        return counted == size;
    }
}
