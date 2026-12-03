package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.domain.FamilyAccount;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Rastreador por requisição (ThreadLocal) para vincular a conta familiar autenticada,
 * registrar execuções de @Tool, itens criados em lote e eventual sinalização de navegação.
 */
@Component
public class ToolExecutionTracker {

    public record TurnSnapshot(
            boolean budgetMutated,
            List<String> executedTools,
            String navigateTo,
            List<String> createdItems
    ) {
    }

    private static final class TurnState {
        private final FamilyAccount account;
        private boolean mutated;
        private final List<String> tools = new ArrayList<>();
        private String navigateTo;
        private final List<String> createdItems = new ArrayList<>();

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

    public void recordBatchCreation(String toolName, String navigateTo, List<String> summaryItems) {
        TurnState state = currentTurn.get();
        if (state != null) {
            state.mutated = true;
            state.tools.add(toolName);
            state.navigateTo = navigateTo;
            if (summaryItems != null) {
                state.createdItems.addAll(summaryItems);
            }
        }
    }

    public TurnSnapshot finishTurn() {
        TurnState state = currentTurn.get();
        currentTurn.remove();
        if (state == null) {
            return new TurnSnapshot(false, List.of(), null, List.of());
        }
        return new TurnSnapshot(
                state.mutated,
                List.copyOf(state.tools),
                state.navigateTo,
                List.copyOf(state.createdItems)
        );
    }
}
