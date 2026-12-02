package com.vitormrock.finagent.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Rastreador por requisição (ThreadLocal) para identificar se o Consultor IA executou
 * ferramentas (@Tool) que alteraram dados persistidos no orçamento durante o turno do chat.
 */
@Component
public class ToolExecutionTracker {

    public record TurnSnapshot(boolean budgetMutated, List<String> executedTools) {
    }

    private static final class TurnState {
        private boolean mutated;
        private final List<String> tools = new ArrayList<>();
    }

    private final ThreadLocal<TurnState> currentTurn = new ThreadLocal<>();

    public void startTurn() {
        currentTurn.set(new TurnState());
    }

    public void recordReadTool(String toolName) {
        TurnState state = currentTurn.get();
        if (state != null) {
            state.tools.add(toolName);
        }
    }

    public void recordMutatingTool(String toolName) {
        TurnState state = currentTurn.get();
        if (state != null) {
            state.mutated = true;
            state.tools.add(toolName);
        }
    }

    public TurnSnapshot finishTurn() {
        TurnState state = currentTurn.get();
        currentTurn.remove();
        if (state == null) {
            return new TurnSnapshot(false, List.of());
        }
        return new TurnSnapshot(state.mutated, List.copyOf(state.tools));
    }
}
