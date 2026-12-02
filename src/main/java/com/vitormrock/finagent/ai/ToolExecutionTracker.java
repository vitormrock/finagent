package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.FamilyAccount;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Rastreador por requisição (ThreadLocal) para vincular a conta familiar autenticada
 * e registrar se o Consultor IA executou ferramentas (@Tool) que alteraram dados no banco.
 */
@Component
public class ToolExecutionTracker {

    public record TurnSnapshot(boolean budgetMutated, List<String> executedTools) {
    }

    private static final class TurnState {
        private final FamilyAccount account;
        private boolean mutated;
        private final List<String> tools = new ArrayList<>();

        private TurnState(FamilyAccount account) {
            this.account = account;
        }
    }

    private final ThreadLocal<TurnState> currentTurn = new ThreadLocal<>();

    public void startTurn() {
        currentTurn.set(new TurnState(null));
    }

    public void startTurn(FamilyAccount account) {
        currentTurn.set(new TurnState(account));
    }

    public Optional<FamilyAccount> getCurrentAccount() {
        TurnState state = currentTurn.get();
        return state != null ? Optional.ofNullable(state.account) : Optional.empty();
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
