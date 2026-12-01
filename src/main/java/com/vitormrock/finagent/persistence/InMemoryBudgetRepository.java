package com.vitormrock.finagent.persistence;

import com.vitormrock.finagent.domain.BudgetRepository;
import com.vitormrock.finagent.domain.ExpenseCategory;
import com.vitormrock.finagent.domain.ExpenseEntry;
import com.vitormrock.finagent.domain.ExpenseScope;
import com.vitormrock.finagent.domain.IncomeEntry;
import com.vitormrock.finagent.domain.IncomeType;
import com.vitormrock.finagent.domain.Money;
import com.vitormrock.finagent.domain.MonthlyBudget;
import com.vitormrock.finagent.domain.PersonOwner;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Repositório em memória pré-carregado com o cenário oficial de aceitação (11/26 -> 2026-11)
 * para execução autônoma da v0.1 sem dependência externa de banco de dados ou Docker.
 */
@Repository
public class InMemoryBudgetRepository implements BudgetRepository {

    public static final YearMonth OFFICIAL_PERIOD = YearMonth.of(2026, 11);

    private final Map<YearMonth, MonthlyBudget> storage = new ConcurrentHashMap<>();

    public InMemoryBudgetRepository() {
        MonthlyBudget november2026 = createOfficialNovember2026Budget();
        storage.put(november2026.yearMonth(), november2026);
    }

    @Override
    public Optional<MonthlyBudget> findByYearMonth(YearMonth yearMonth) {
        return Optional.ofNullable(storage.get(yearMonth));
    }

    public static MonthlyBudget createOfficialNovember2026Budget() {
        List<IncomeEntry> incomes = List.of(
                new IncomeEntry(
                        "inc-1",
                        "Dia 28: Mãe (Entrada 1)",
                        Money.of("300.00"),
                        Money.of("900.00"),
                        28,
                        IncomeType.CASH,
                        PersonOwner.MOTHER,
                        true,
                        "De R$ 900,00 — desconto banco"
                ),
                new IncomeEntry(
                        "inc-2",
                        "Dia 28: Mãe (Entrada 2)",
                        Money.of("650.00"),
                        null,
                        28,
                        IncomeType.CASH,
                        PersonOwner.MOTHER,
                        false,
                        ""
                ),
                new IncomeEntry(
                        "inc-3",
                        "Dia 01: Meu Salário",
                        Money.of("2100.00"),
                        null,
                        1,
                        IncomeType.CASH,
                        PersonOwner.USER,
                        false,
                        ""
                ),
                new IncomeEntry(
                        "inc-4",
                        "Dia 01: Mãe (Salário)",
                        Money.of("2000.00"),
                        null,
                        1,
                        IncomeType.CASH,
                        PersonOwner.MOTHER,
                        false,
                        ""
                ),
                new IncomeEntry(
                        "inc-5",
                        "Dia 05: Mãe (Extra)",
                        Money.of("500.00"),
                        null,
                        5,
                        IncomeType.CASH,
                        PersonOwner.MOTHER,
                        false,
                        ""
                ),
                new IncomeEntry(
                        "inc-6",
                        "Benefício: Vale Alimentação",
                        Money.of("500.00"),
                        null,
                        null,
                        IncomeType.FOOD_VOUCHER,
                        PersonOwner.BENEFIT,
                        true,
                        "Cobre 100% da comida"
                )
        );

        List<ExpenseEntry> expenses = List.of(
                // Moradia, Educação & Essenciais (Subtotal: 3483.18)
                new ExpenseEntry(
                        "exp-1",
                        "Aluguel",
                        Money.of("2300.00"),
                        ExpenseCategory.MORADIA_ESSENCIAIS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        "Minha conta"
                ),
                new ExpenseEntry(
                        "exp-2",
                        "Comida / Mercado",
                        Money.of("500.00"),
                        ExpenseCategory.ALIMENTACAO,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        "100% coberto pelo VA"
                ),
                new ExpenseEntry(
                        "exp-3",
                        "Luz (Energia)",
                        Money.of("300.00"),
                        ExpenseCategory.MORADIA_ESSENCIAIS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        "Editável — clique no valor"
                ),
                new ExpenseEntry(
                        "exp-4",
                        "Faculdade",
                        Money.of("215.18"),
                        ExpenseCategory.MORADIA_ESSENCIAIS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),
                new ExpenseEntry(
                        "exp-5",
                        "Internet",
                        Money.of("120.00"),
                        ExpenseCategory.MORADIA_ESSENCIAIS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),
                new ExpenseEntry(
                        "exp-6",
                        "TIM (Celular)",
                        Money.of("48.00"),
                        ExpenseCategory.MORADIA_ESSENCIAIS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),

                // Saúde, Rotina & Assinaturas (Subtotal: 454.00)
                new ExpenseEntry(
                        "exp-7",
                        "Academia",
                        Money.of("158.00"),
                        ExpenseCategory.SAUDE_ROTINA,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),
                new ExpenseEntry(
                        "exp-8",
                        "Dentista (Mãe)",
                        Money.of("140.00"),
                        ExpenseCategory.SAUDE_ROTINA,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        "Conta mãe"
                ),
                new ExpenseEntry(
                        "exp-9",
                        "Barbeiro",
                        Money.of("120.00"),
                        ExpenseCategory.SAUDE_ROTINA,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),
                new ExpenseEntry(
                        "exp-10",
                        "YouTube Premium / Gemini",
                        Money.of("36.00"),
                        ExpenseCategory.SAUDE_ROTINA,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        ""
                ),

                // Compras & Parcelamentos (Subtotal: 674.90)
                new ExpenseEntry(
                        "exp-11",
                        "Stela (Mãe)",
                        Money.of("250.00"),
                        ExpenseCategory.COMPRAS_PARCELAMENTOS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        true,
                        "Parcela 4x"
                ),
                new ExpenseEntry(
                        "exp-12",
                        "Roupa Stella",
                        Money.of("185.00"),
                        ExpenseCategory.COMPRAS_PARCELAMENTOS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        false,
                        "Parcela 9x"
                ),
                new ExpenseEntry(
                        "exp-13",
                        "Joia Tia Carla",
                        Money.of("149.90"),
                        ExpenseCategory.COMPRAS_PARCELAMENTOS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        true,
                        ""
                ),
                new ExpenseEntry(
                        "exp-14",
                        "Boticário",
                        Money.of("90.00"),
                        ExpenseCategory.COMPRAS_PARCELAMENTOS,
                        ExpenseScope.UNIFIED,
                        false,
                        true,
                        true,
                        "Parcela 2x"
                )
        );

        return new MonthlyBudget(OFFICIAL_PERIOD, incomes, expenses);
    }
}
