package com.vitormrock.finagent.domain;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Serviço de domínio puro responsável pela matemática do orçamento familiar:
 * 1. Consolidação de entradas em dinheiro + Vale Alimentação (VA).
 * 2. Abatimento prioritário de despesas ALIMENTACAO pelo VA (excedente sai do dinheiro).
 * 3. Suporte a lista dinâmica de N moradores nos modos CAIXA_UNICO e SO_CONTAS_DA_CASA,
 *    sempre com BigDecimal (escala 2, RoundingMode.HALF_UP).
 * 4. Projeção futura excluindo despesas com excludeInProjection = true.
 */
@Service
public class BudgetCalculatorService {

    private static final List<FamilyMember> DEFAULT_TWO_MEMBERS = List.of(
            new FamilyMember("mbr-default-1", "Você", 1, true),
            new FamilyMember("mbr-default-2", "Mãe", 2, true)
    );

    public BudgetCalculationReport calculate(MonthlyBudget budget) {
        return calculate(budget, DEFAULT_TWO_MEMBERS, SplitMode.CAIXA_UNICO);
    }

    public BudgetCalculationReport calculate(
            MonthlyBudget budget,
            List<FamilyMember> members,
            SplitMode splitMode
    ) {
        Objects.requireNonNull(budget, "MonthlyBudget must not be null");
        List<FamilyMember> effectiveMembers = (members == null || members.isEmpty())
                ? DEFAULT_TWO_MEMBERS
                : members;
        SplitMode effectiveMode = splitMode != null ? splitMode : SplitMode.CAIXA_UNICO;

        List<ExpenseEntry> activeExpenses = budget.expenses().stream()
                .filter(ExpenseEntry::active)
                .toList();

        BudgetScenarioResult current = calculateScenario(
                budget.incomes(),
                activeExpenses,
                effectiveMembers,
                effectiveMode
        );

        // Regra 6: Projeção excluindo despesas marcadas como excludeInProjection = true
        BigDecimal excludedInstallmentsTotal = activeExpenses.stream()
                .filter(ExpenseEntry::excludeInProjection)
                .map(ExpenseEntry::amount)
                .reduce(Money.ZERO, BigDecimal::add);

        List<ExpenseEntry> projectedExpenseEntries = activeExpenses.stream()
                .filter(expense -> !expense.excludeInProjection())
                .toList();

        BudgetScenarioResult projected = calculateScenario(
                budget.incomes(),
                projectedExpenseEntries,
                effectiveMembers,
                effectiveMode
        );

        BigDecimal monthlyGainPerPerson = projected.splitEach().subtract(current.splitEach());

        ProjectionSummary projectionSummary = new ProjectionSummary(
                excludedInstallmentsTotal,
                projected.totalExpenses(),
                projected.freeBalance(),
                projected.splitEach(),
                projected.userShare(),
                projected.motherShare(),
                monthlyGainPerPerson,
                projected.memberShares()
        );

        return new BudgetCalculationReport(budget.yearMonth(), current, projectionSummary);
    }

    private BudgetScenarioResult calculateScenario(
            List<IncomeEntry> incomes,
            List<ExpenseEntry> expenses,
            List<FamilyMember> members,
            SplitMode splitMode
    ) {
        int memberCount = Math.max(1, members.size());
        Map<String, FamilyMember> memberById = new LinkedHashMap<>();
        Map<String, BigDecimal> ownIncomeByMember = new LinkedHashMap<>();
        Map<String, BigDecimal> personalExpensesByMember = new LinkedHashMap<>();
        Map<String, BigDecimal> explicitScopeDeductionByMember = new LinkedHashMap<>();

        for (FamilyMember member : members) {
            memberById.put(member.id(), member);
            ownIncomeByMember.put(member.id(), Money.ZERO);
            personalExpensesByMember.put(member.id(), Money.ZERO);
            explicitScopeDeductionByMember.put(member.id(), Money.ZERO);
        }

        String firstMemberId = members.getFirst().id();
        String secondMemberId = members.size() >= 2 ? members.get(1).id() : null;

        // Regra 1: Renda Total = Soma das Entradas em Dinheiro + Benefício (Vale Alimentação)
        BigDecimal cashIncome = Money.ZERO;
        BigDecimal foodVoucherIncome = Money.ZERO;
        BigDecimal sharedHouseIncome = Money.ZERO;

        for (IncomeEntry income : incomes) {
            switch (income.type()) {
                case CASH -> cashIncome = cashIncome.add(income.amount());
                case FOOD_VOUCHER -> foodVoucherIncome = foodVoucherIncome.add(income.amount());
            }

            String assignedMemberId = resolveIncomeMemberId(income, memberById, firstMemberId, secondMemberId);
            if (assignedMemberId != null) {
                ownIncomeByMember.put(
                        assignedMemberId,
                        ownIncomeByMember.get(assignedMemberId).add(income.amount())
                );
            } else {
                sharedHouseIncome = sharedHouseIncome.add(income.amount());
            }
        }
        BigDecimal totalIncome = cashIncome.add(foodVoucherIncome);

        // Agrupa subtotais, escopos e separa categoria ALIMENTACAO para aplicar a regra do VA
        BigDecimal foodExpenses = Money.ZERO;
        BigDecimal nonFoodExpenses = Money.ZERO;
        BigDecimal houseSharedExpenses = Money.ZERO;
        BigDecimal unifiedPotExpenses = Money.ZERO;

        Map<ExpenseGroup, BigDecimal> subtotalsByGroup = new EnumMap<>(ExpenseGroup.class);
        for (ExpenseGroup group : ExpenseGroup.values()) {
            subtotalsByGroup.put(group, Money.ZERO);
        }

        for (ExpenseEntry expense : expenses) {
            BigDecimal amount = expense.amount();

            if (expense.category() == ExpenseCategory.ALIMENTACAO) {
                foodExpenses = foodExpenses.add(amount);
            } else {
                nonFoodExpenses = nonFoodExpenses.add(amount);
            }

            ExpenseGroup group = expense.category().getGroup();
            subtotalsByGroup.put(group, subtotalsByGroup.get(group).add(amount));

            String assignedMemberId = resolveExpenseMemberId(expense, memberById, firstMemberId, secondMemberId);
            if (assignedMemberId != null) {
                personalExpensesByMember.put(
                        assignedMemberId,
                        personalExpensesByMember.get(assignedMemberId).add(amount)
                );
            } else {
                houseSharedExpenses = houseSharedExpenses.add(amount);
            }

            switch (expense.scope()) {
                case UNIFIED -> unifiedPotExpenses = unifiedPotExpenses.add(amount);
                case USER_SHARE -> explicitScopeDeductionByMember.put(
                        firstMemberId,
                        explicitScopeDeductionByMember.get(firstMemberId).add(amount)
                );
                case MOTHER_SHARE -> {
                    String targetId = secondMemberId != null ? secondMemberId : firstMemberId;
                    explicitScopeDeductionByMember.put(
                            targetId,
                            explicitScopeDeductionByMember.get(targetId).add(amount)
                    );
                }
            }
        }

        // Regra 2: O VA cobre prioritariamente despesas de ALIMENTACAO; o que exceder sai do caixa em dinheiro
        BigDecimal coveredByVoucher = foodVoucherIncome.min(foodExpenses);
        BigDecimal foodPaidFromCash = foodExpenses.subtract(coveredByVoucher);
        BigDecimal remainingVoucher = foodVoucherIncome.subtract(coveredByVoucher);

        FoodVoucherAllocation foodVoucherAllocation = new FoodVoucherAllocation(
                foodVoucherIncome,
                foodExpenses,
                coveredByVoucher,
                foodPaidFromCash,
                remainingVoucher
        );

        // Regra 3: Total de Despesas = Soma de todas as despesas ativas consideradas no cenário
        BigDecimal totalExpenses = foodExpenses.add(nonFoodExpenses);
        BigDecimal cashExpenses = nonFoodExpenses.add(foodPaidFromCash);

        // Regra 4: Sobra Livre Mensal = Renda Total - Total de Despesas
        BigDecimal freeBalance = totalIncome.subtract(totalExpenses);
        BigDecimal freeCashBalance = cashIncome.subtract(cashExpenses);

        // Regra 5 + Dois Modos de Divisão entre N moradores:
        BigDecimal sharePercentage = Money.divideByCount(Money.HUNDRED, memberCount);
        BigDecimal splitEach;
        List<MemberShareSummary> memberShares = new ArrayList<>(memberCount);

        if (splitMode == SplitMode.CAIXA_UNICO) {
            BigDecimal unifiedFreeBalance = totalIncome.subtract(unifiedPotExpenses);
            splitEach = Money.divideByCount(unifiedFreeBalance, memberCount);
            BigDecimal equalHouseExpenseShare = Money.divideByCount(unifiedPotExpenses, memberCount);

            for (FamilyMember member : members) {
                BigDecimal remaining = splitEach.subtract(explicitScopeDeductionByMember.get(member.id()));
                memberShares.add(new MemberShareSummary(
                        member.id(),
                        member.name(),
                        sharePercentage,
                        ownIncomeByMember.get(member.id()),
                        equalHouseExpenseShare,
                        personalExpensesByMember.get(member.id()),
                        remaining
                ));
            }
        } else {
            // Modo SO_CONTAS_DA_CASA: cada morador mantém suas próprias entradas, racha igualmente
            // apenas as contas "Da Casa" e desconta da própria parte as contas marcadas com seu nome.
            splitEach = Money.divideByCount(freeBalance, memberCount);
            BigDecimal houseExpenseSharePerMember = Money.divideByCount(houseSharedExpenses, memberCount);
            BigDecimal netHouseCostPerMember = Money.divideByCount(
                    houseSharedExpenses.subtract(sharedHouseIncome),
                    memberCount
            );

            for (FamilyMember member : members) {
                BigDecimal ownIncome = ownIncomeByMember.get(member.id());
                BigDecimal personal = personalExpensesByMember.get(member.id());
                BigDecimal remaining = ownIncome.subtract(netHouseCostPerMember).subtract(personal);
                memberShares.add(new MemberShareSummary(
                        member.id(),
                        member.name(),
                        sharePercentage,
                        ownIncome,
                        houseExpenseSharePerMember,
                        personal,
                        remaining
                ));
            }
        }

        BigDecimal userShare = memberShares.getFirst().remainingBalance();
        BigDecimal motherShare = memberShares.size() >= 2
                ? memberShares.get(1).remainingBalance()
                : Money.ZERO;

        BigDecimal commitmentPercentage = Money.percentage(totalExpenses, totalIncome);

        return new BudgetScenarioResult(
                splitMode,
                cashIncome,
                foodVoucherIncome,
                totalIncome,
                totalExpenses,
                cashExpenses,
                freeBalance,
                freeCashBalance,
                splitEach,
                userShare,
                motherShare,
                commitmentPercentage,
                foodVoucherAllocation,
                subtotalsByGroup,
                memberShares
        );
    }

    private String resolveIncomeMemberId(
            IncomeEntry income,
            Map<String, FamilyMember> memberById,
            String firstMemberId,
            String secondMemberId
    ) {
        if (income.memberId() != null) {
            return memberById.containsKey(income.memberId()) ? income.memberId() : null;
        }
        return switch (income.owner()) {
            case USER -> firstMemberId;
            case MOTHER -> secondMemberId;
            case BENEFIT, HOUSE -> null;
        };
    }

    private String resolveExpenseMemberId(
            ExpenseEntry expense,
            Map<String, FamilyMember> memberById,
            String firstMemberId,
            String secondMemberId
    ) {
        if (expense.memberId() != null) {
            return memberById.containsKey(expense.memberId()) ? expense.memberId() : null;
        }
        return switch (expense.scope()) {
            case USER_SHARE -> firstMemberId;
            case MOTHER_SHARE -> secondMemberId;
            case UNIFIED -> null;
        };
    }
}
