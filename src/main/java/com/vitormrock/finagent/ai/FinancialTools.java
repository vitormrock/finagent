package com.vitormrock.finagent.ai;

import com.vitormrock.finagent.api.BatchRegistrationResponse;
import com.vitormrock.finagent.api.BudgetResponse;
import com.vitormrock.finagent.api.ExpenseMutationResponse;
import com.vitormrock.finagent.api.MonthComparisonResponse;
import com.vitormrock.finagent.api.PurchaseSimulationResponse;
import com.vitormrock.finagent.api.SalarySimulationResponse;
import com.vitormrock.finagent.domain.BudgetOverview;
import com.vitormrock.finagent.domain.BudgetService;
import com.vitormrock.finagent.domain.BudgetSimulatorService;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.FamilyAccount;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.Money;
import com.vitormrock.finagent.domain.MonthComparisonReport;
import com.vitormrock.finagent.domain.PurchaseSimulationResult;
import com.vitormrock.finagent.domain.ResourceNotFoundException;
import com.vitormrock.finagent.domain.SalarySimulationResult;
import com.vitormrock.finagent.security.AuthenticatedUserProvider;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Ferramentas financeiras (@Tool) expostas ao Gemini via Spring AI, isoladas estritamente
 * para os dados da família autenticada e cientes da lista dinâmica de moradores e do modo de divisão.
 */
@Component
public class FinancialTools {

    public record BatchIncomeItem(
            @ToolParam(description = "Descrição da entrada, ex: Meu Salário, Salário da Mãe, Vale Alimentação")
            String description,
            @ToolParam(description = "Valor em Reais, ex: 2100.00")
            BigDecimal amount,
            @ToolParam(description = "Nome do morador dono (ex: Vitor, Mãe, Meu) ou 'Da Casa' para compartilhada", required = false)
            String memberOrHouse,
            @ToolParam(description = "Tipo: CASH (dinheiro/salário) ou FOOD_VOUCHER (Vale Alimentação)", required = false)
            IncomeType type,
            @ToolParam(description = "Dia do mês em que cai (1 a 31), opcional", required = false)
            Integer receiptDay,
            @ToolParam(description = "Se já caiu na conta (true/false), opcional", required = false)
            Boolean received
    ) {
    }

    public record BatchExpenseItem(
            @ToolParam(description = "Nome da conta, ex: Aluguel, Luz, Dentista da Mãe")
            String description,
            @ToolParam(description = "Valor em Reais, ex: 300.00")
            BigDecimal amount,
            @ToolParam(description = "Nome do morador dono da conta (ex: Mãe, Vitor) ou 'Da Casa' para conta compartilhada", required = false)
            String memberOrHouse,
            @ToolParam(description = "Dia de vencimento no mês (1 a 31), opcional, ex: 10", required = false)
            Integer dueDay,
            @ToolParam(description = "Categoria: MORADIA_ESSENCIAIS, ALIMENTACAO, SAUDE_ROTINA ou COMPRAS_PARCELAMENTOS", required = false)
            ExpenseCategory category,
            @ToolParam(description = "true se for conta fixa mensal, false se for gasto pontual/parcela", required = false)
            Boolean recurring,
            @ToolParam(description = "true se já estiver paga, false se pendente", required = false)
            Boolean paid
    ) {
    }

    private final BudgetService budgetService;
    private final BudgetSimulatorService simulatorService;
    private final ToolExecutionTracker executionTracker;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    public FinancialTools(
            BudgetService budgetService,
            BudgetSimulatorService simulatorService,
            ToolExecutionTracker executionTracker,
            AuthenticatedUserProvider authenticatedUserProvider
    ) {
        this.budgetService = Objects.requireNonNull(budgetService);
        this.simulatorService = Objects.requireNonNull(simulatorService);
        this.executionTracker = Objects.requireNonNull(executionTracker);
        this.authenticatedUserProvider = Objects.requireNonNull(authenticatedUserProvider);
    }

    @Tool(description = "Consulta o resumo completo das contas da casa no mês (moradores cadastrados, modo de divisão ativo Caixa Único ou Só Contas da Casa, entradas, contas ordenadas por vencimento e resumo individual de cada morador).")
    public BudgetResponse getBudgetSummary(
            @ToolParam(description = "Período no formato YYYY-MM. Se omitido, usa 2026-11.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        executionTracker.recordReadTool("getBudgetSummary");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        BudgetOverview overview = budgetService.getBudgetOverview(account, targetPeriod);
        return BudgetResponse.fromDomain(overview);
    }

    @Tool(description = "Compara todos os meses já cadastrados pela família (entradas, contas pagas, contas pendentes e evolução da sobra real mês a mês).")
    public MonthComparisonResponse compareMonths() {
        FamilyAccount account = resolveCurrentAccount();
        executionTracker.recordReadTool("compareMonths");
        MonthComparisonReport report = budgetService.compareMonths(account);
        return MonthComparisonResponse.fromDomain(report);
    }

    @Tool(description = "Registra em lote várias entradas (salários/extras/VA) e contas do mês de uma só vez a partir de texto livre do usuário, reconhecendo o morador dono (ou 'Da Casa') e o dia de vencimento.")
    @Transactional
    public BatchRegistrationResponse registerBatchItems(
            @ToolParam(description = "Lista de entradas financeiras identificadas na mensagem (salários, extras, VA)", required = false)
            List<BatchIncomeItem> incomes,
            @ToolParam(description = "Lista de contas/despesas identificadas na mensagem (aluguel, luz, mercado, etc.)", required = false)
            List<BatchExpenseItem> expenses,
            @ToolParam(description = "Período YYYY-MM onde salvar os itens. Se omitido, usa o mês da conversa.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);

        List<BudgetService.BatchIncomeDraft> incomeDrafts = incomes == null ? List.of() : incomes.stream()
                .map(i -> new BudgetService.BatchIncomeDraft(
                        i.description(),
                        i.amount(),
                        i.memberOrHouse(),
                        i.type(),
                        i.receiptDay(),
                        i.received()
                ))
                .toList();

        List<BudgetService.BatchExpenseDraft> expenseDrafts = expenses == null ? List.of() : expenses.stream()
                .map(e -> new BudgetService.BatchExpenseDraft(
                        e.description(),
                        e.amount(),
                        e.memberOrHouse(),
                        e.dueDay(),
                        e.category(),
                        e.recurring(),
                        e.paid()
                ))
                .toList();

        BudgetService.BatchRegistrationResult result = budgetService.registerBatchItems(
                account,
                targetPeriod,
                incomeDrafts,
                expenseDrafts
        );
        executionTracker.recordBatchCreation("registerBatchItems", "casa", result.createdItemsSummary());
        return BatchRegistrationResponse.fromDomain(result);
    }

    @Tool(description = "Atualiza o valor em Reais (com centavos), se já foi paga (paid) ou o nome de uma conta existente da família autenticada.")
    @Transactional
    public ExpenseMutationResponse updateExpense(
            @ToolParam(description = "ID da conta (ex: exp-3) ou nome da conta (ex: Luz, Aluguel, Internet)")
            String expenseIdOrName,
            @ToolParam(description = "Novo valor em Reais com centavos (ex: 268.50). Opcional.", required = false)
            BigDecimal newAmount,
            @ToolParam(description = "Status pago: true para paga, false para pendente. Opcional.", required = false)
            Boolean paid,
            @ToolParam(description = "Novo nome/descrição da conta. Opcional.", required = false)
            String newDescription,
            @ToolParam(description = "Período YYYY-MM usado ao buscar pelo nome. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        String resolvedId = resolveExpenseId(account, targetPeriod, expenseIdOrName);

        BudgetService.ExpenseMutationResult result = budgetService.updateExpense(
                account,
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

    /**
     * Sobrecarga de compatibilidade direta em Java.
     */
    @Transactional
    public ExpenseMutationResponse createExpense(
            String description,
            BigDecimal amount,
            ExpenseCategory category,
            ExpenseScope scope,
            String note,
            String yearMonth
    ) {
        return createExpense(description, amount, category, scope, null, null, note, yearMonth);
    }

    @Tool(description = "Adiciona uma nova conta/despesa na casa da família autenticada, associando a um morador específico pelo nome ou à opção 'Da Casa', com dia de vencimento opcional.")
    @Transactional
    public ExpenseMutationResponse createExpense(
            @ToolParam(description = "Nome da conta ou gasto, ex: Shampoo para Vanessa")
            String description,
            @ToolParam(description = "Valor em Reais, ex: 65.00")
            BigDecimal amount,
            @ToolParam(description = "Categoria: ALIMENTACAO, MORADIA_ESSENCIAIS, SAUDE_ROTINA ou COMPRAS_PARCELAMENTOS", required = false)
            ExpenseCategory category,
            @ToolParam(description = "Escopo opcional: UNIFIED (padrão), USER_SHARE ou MOTHER_SHARE", required = false)
            ExpenseScope scope,
            @ToolParam(description = "Nome do morador dono da conta (ex: Vitor, Mãe Leda) ou 'Da Casa' para conta compartilhada", required = false)
            String memberOrHouse,
            @ToolParam(description = "Dia de vencimento opcional (1 a 31)", required = false)
            Integer dueDay,
            @ToolParam(description = "Observação opcional", required = false)
            String note,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        ExpenseCategory effectiveCategory = category != null ? category : ExpenseCategory.COMPRAS_PARCELAMENTOS;
        String resolvedMemberId = memberOrHouse != null
                ? budgetService.resolveMemberIdFromHint(account, memberOrHouse, false, false)
                : null;
        ExpenseScope effectiveScope = scope != null
                ? scope
                : (memberOrHouse != null ? ExpenseScope.UNIFIED : ExpenseScope.USER_SHARE);

        BudgetService.ExpenseMutationResult result = budgetService.createExpense(
                account,
                targetPeriod,
                description,
                Money.scale(amount),
                effectiveCategory,
                effectiveScope,
                resolvedMemberId,
                dueDay,
                null,
                false,
                false,
                note != null ? note : "Adicionado pela conversa com a IA"
        );
        executionTracker.recordMutatingTool("createExpense");
        return ExpenseMutationResponse.fromDomain(result);
    }

    @Tool(description = "Testa se uma compra cabe no bolso sem salvar no banco, retornando o semáforo (SAFE, CAUTION ou DANGER) e quanto sobra depois.")
    public PurchaseSimulationResponse simulatePurchase(
            @ToolParam(description = "O que deseja comprar, ex: Shampoo")
            String description,
            @ToolParam(description = "Valor em Reais, ex: 65.00")
            BigDecimal amount,
            @ToolParam(description = "De onde sai: USER_SHARE (padrão, só da sua parte), UNIFIED (da casa) ou MOTHER_SHARE", required = false)
            ExpenseScope scope,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        executionTracker.recordReadTool("simulatePurchase");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        PurchaseSimulationResult result = simulatorService.simulatePurchase(
                account.id(),
                targetPeriod,
                description,
                Money.scale(amount),
                scope != null ? scope : ExpenseScope.USER_SHARE
        );
        return PurchaseSimulationResponse.fromDomain(result);
    }

    @Tool(description = "Simula aumento de renda/salário no futuro e sugere como dividir o ganho extra (50% guardar, 30% quitar parcelas/sonhos, 20% aproveitar a vida).")
    public SalarySimulationResponse simulateSalaryIncrease(
            @ToolParam(description = "Novo valor de salário mensal em Reais, ex: 3500.00")
            BigDecimal newUserSalary,
            @ToolParam(description = "Nova renda da outra pessoa da casa (opcional)", required = false)
            BigDecimal newMotherCashIncome,
            @ToolParam(description = "Se true, considera o fim do desconto bancário na entrada", required = false)
            Boolean removeBankDiscount,
            @ToolParam(description = "Se true, simula sem as parcelas que vão acabar", required = false)
            Boolean excludeInstallments,
            @ToolParam(description = "Período YYYY-MM. Padrão: 2026-11.", required = false)
            String yearMonth
    ) {
        FamilyAccount account = resolveCurrentAccount();
        executionTracker.recordReadTool("simulateSalaryIncrease");
        YearMonth targetPeriod = parsePeriodOrDefault(yearMonth);
        SalarySimulationResult result = simulatorService.simulateSalaryIncrease(
                account.id(),
                targetPeriod,
                Money.scale(newUserSalary),
                newMotherCashIncome != null ? Money.scale(newMotherCashIncome) : null,
                Boolean.TRUE.equals(removeBankDiscount),
                Boolean.TRUE.equals(excludeInstallments)
        );
        return SalarySimulationResponse.fromDomain(result);
    }

    private FamilyAccount resolveCurrentAccount() {
        return executionTracker.getCurrentAccount()
                .orElseGet(authenticatedUserProvider::getAuthenticatedAccount);
    }

    private YearMonth parsePeriodOrDefault(String yearMonth) {
        if (yearMonth == null || yearMonth.isBlank()) {
            return BudgetSimulatorService.DEFAULT_REFERENCE_PERIOD;
        }
        return YearMonth.parse(yearMonth.trim());
    }

    private String resolveExpenseId(FamilyAccount account, YearMonth period, String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            throw new IllegalArgumentException("Informe o identificador ou o nome da conta");
        }
        String trimmed = idOrName.trim();
        List<ExpenseEntry> activeExpenses = budgetService.getBudgetOverview(account, period).budget().expenses().stream()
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
