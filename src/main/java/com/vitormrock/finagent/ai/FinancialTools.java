package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.api.BudgetResponse;
import com.vitormrock.finagent.api.ExpenseMutationResponse;
import com.vitormrock.finagent.api.PurchaseSimulationResponse;
import com.vitormrock.finagent.api.SalarySimulationResponse;
import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.Money;
import com.vitormrock.finagent.domain.PurchaseSimulationResult;
import com.vitormrock.finagent.domain.ResourceNotFoundException;
import com.vitormrock.finagent.domain.SalarySimulationResult;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Ferramentas financeiras (@Tool) expostas ao modelo Gemini via Spring AI para consulta real
 * e mutação transacional sobre o banco de dados PostgreSQL usando BigDecimal.
 */
@Component
public class FinancialTools {

    private final BudgetService budgetService;
    private final BudgetSimulatorService simulatorService;
    private final ToolExecutionTracker executionTracker;

    public FinancialTools(
            BudgetService budgetService,
            BudgetSimulatorService simulatorService,
            ToolExecutionTracker executionTracker
    ) {
        this.budgetService = Objects.requireNonNull(budgetService);
        this.simulatorService = Objects.requireNonNull(simulatorService);
        this.executionTracker = Objects.requireNonNull(executionTracker);
    }

    @Tool(description = "Consulta o resumo completo do orçamento mensal (entradas, despesas, sobra livre, regra do Vale Alimentação, divisão 50/50 entre usuário e mãe e projeção sem as 3 parcelas).")
    public BudgetResponse getBudgetSummary(
            @ToolParam(description = "Período no formato YYYY-MM. Se omitido, usa 2026-11.", required = false)
            String yearMonth
    ) {
        executionTracker.recordReadTool("getBudgetSummary");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        BudgetOverview overview = budgetService.getBudgetOverview(targetPeriod);
        return BudgetResponse.fromDomain(overview);
    }

    @Tool(description = "Atualiza o valor em Reais (com centavos), o status de pagamento (paid) ou a descrição de uma despesa existente, localizando pelo ID (ex: exp-3) ou pelo nome da conta (ex: Luz, Aluguel, Internet).")
    public ExpenseMutationResponse updateExpense(
            @ToolParam(description = "ID da despesa (ex: exp-3) ou parte do nome da conta (ex: Luz)")
            String expenseIdOrName,
            @ToolParam(description = "Novo valor em Reais com centavos (ex: 268.50). Opcional se quiser apenas alterar paid ou descrição.", required = false)
            BigDecimal newAmount,
            @ToolParam(description = "Novo status de pagamento: true para paga, false para pendente. Opcional.", required = false)
            Boolean paid,
            @ToolParam(description = "Nova descrição da despesa. Opcional.", required = false)
            String newDescription,
            @ToolParam(description = "Período YYYY-MM usado ao buscar despesa pelo nome. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        String resolvedId = resolveExpenseId(targetPeriod, expenseIdOrName);

        BudgetService.ExpenseMutationResult result = budgetService.updateExpense(
                resolvedId,
                newAmount != null ? Money.scale(newAmount) : null,
                paid,
                newDescription,
                null,
                null
        );
        executionTracker.recordMutatingTool("updateExpense");
        return ExpenseMutationResponse.fromDomain(result);
    }

    @Tool(description = "Lança e persiste uma nova despesa no orçamento mensal, escolhendo se o valor abate do caixa unificado (UNIFIED, divide 50/50) ou apenas da metade individual (USER_SHARE ou MOTHER_SHARE).")
    public ExpenseMutationResponse createExpense(
            @ToolParam(description = "Descrição clara da despesa, ex: Shampoo para Vanessa")
            String description,
            @ToolParam(description = "Valor da despesa em Reais, ex: 65.00")
            BigDecimal amount,
            @ToolParam(description = "Categoria: ALIMENTACAO, MORADIA_ESSENCIAIS, SAUDE_ROTINA ou COMPRAS_PARCELAMENTOS", required = false)
            ExpenseCategory category,
            @ToolParam(description = "Escopo de abatimento: UNIFIED (caixa unificado 50/50), USER_SHARE (apenas metade do usuário) ou MOTHER_SHARE (apenas metade da mãe)", required = false)
            ExpenseScope scope,
            @ToolParam(description = "Observação adicional opcional", required = false)
            String note,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        ExpenseCategory effectiveCategory = category != null ? category : ExpenseCategory.COMPRAS_PARCELAMENTOS;
        ExpenseScope effectiveScope = scope != null ? scope : ExpenseScope.USER_SHARE;

        BudgetService.ExpenseMutationResult result = budgetService.createExpense(
                targetPeriod,
                description,
                Money.scale(amount),
                effectiveCategory,
                effectiveScope,
                false,
                false,
                note != null ? note : "Lançado via Consultor IA"
        );
        executionTracker.recordMutatingTool("createExpense");
        return ExpenseMutationResponse.fromDomain(result);
    }

    @Tool(description = "Simula o impacto de uma compra ('Posso comprar?') sem gravar no banco, retornando o semáforo (SAFE, CAUTION ou DANGER), percentual comprometido e novo saldo.")
    public PurchaseSimulationResponse simulatePurchase(
            @ToolParam(description = "Descrição da compra planejada, ex: Shampoo para Vanessa")
            String description,
            @ToolParam(description = "Valor da compra em Reais, ex: 65.00")
            BigDecimal amount,
            @ToolParam(description = "Escopo: USER_SHARE (padrão, metade do usuário), UNIFIED (caixa unificado) ou MOTHER_SHARE", required = false)
            ExpenseScope scope,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        executionTracker.recordReadTool("simulatePurchase");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        PurchaseSimulationResult result = simulatorService.simulatePurchase(
                targetPeriod,
                description,
                Money.scale(amount),
                scope != null ? scope : ExpenseScope.USER_SHARE
        );
        return PurchaseSimulationResponse.fromDomain(result);
    }

    @Tool(description = "Simula um aumento de salário futuro do usuário e calcula a nova sobra livre, a nova divisão 50/50 e a sugestão de alocação 50/30/20 (Reserva, Metas/Parcelas e Lazer) sobre a sobra extra.")
    public SalarySimulationResponse simulateSalaryIncrease(
            @ToolParam(description = "Novo salário mensal simulado do usuário em Reais, ex: 3500.00")
            BigDecimal newUserSalary,
            @ToolParam(description = "Nova renda em dinheiro simulada da mãe (opcional)", required = false)
            BigDecimal newMotherCashIncome,
            @ToolParam(description = "Se true, remove o desconto bancário de R$ 600 da Entrada 1 da mãe", required = false)
            Boolean removeBankDiscount,
            @ToolParam(description = "Se true, exclui as 3 parcelas marcadas com excludeInProjection", required = false)
            Boolean excludeInstallments,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        executionTracker.recordReadTool("simulateSalaryIncrease");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        SalarySimulationResult result = simulatorService.simulateSalaryIncrease(
                targetPeriod,
                Money.scale(newUserSalary),
                newMotherCashIncome != null ? Money.scale(newMotherCashIncome) : null,
                Boolean.TRUE.equals(removeBankDiscount),
                Boolean.TRUE.equals(excludeInstallments)
        );
        return SalarySimulationResponse.fromDomain(result);
    }

    private YearMonth parsePeriodOrDefault(String yearMonth) {
        if (yearMonth == null || yearMonth.isBlank()) {
            return BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        }
        return YearMonth.parse(yearMonth.trim());
    }

    private String resolveExpenseId(YearMonth period, String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            throw new IllegalArgumentException("Informe o ID ou o nome da despesa");
        }
        String trimmed = idOrName.trim();
        List<ExpenseEntry> activeExpenses = budgetService.getBudgetOverview(period).budget().expenses().stream()
                .filter(ExpenseEntry::active)
                .toList();

        for (ExpenseEntry expense : activeExpenses) {
            if (expense.id().equalsIgnoreCase(trimmed)) {
                return expense.id();
            }
        }

        String normalizedQuery = normalizeText(trimmed);
        for (ExpenseEntry expense : activeExpenses) {
            if (normalizeText(expense.description()).contains(normalizedQuery)) {
                return expense.id();
            }
        }

        throw new ResourceNotFoundException("Despesa", trimmed);
    }

    private String normalizeText(String input) {
        String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
