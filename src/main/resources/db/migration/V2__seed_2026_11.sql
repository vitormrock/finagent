INSERT INTO monthly_budgets (id, year_month)
VALUES ('budget-2026-11', '2026-11');

INSERT INTO incomes (id, budget_id, description, amount, original_amount, receipt_day, type, owner, received, note, sort_order)
VALUES
    ('inc-1', 'budget-2026-11', 'Dia 28: Mãe (Entrada 1)', 300.00, 900.00, 28, 'CASH', 'MOTHER', TRUE, 'De R$ 900,00 — desconto banco', 1),
    ('inc-2', 'budget-2026-11', 'Dia 28: Mãe (Entrada 2)', 650.00, NULL, 28, 'CASH', 'MOTHER', FALSE, '', 2),
    ('inc-3', 'budget-2026-11', 'Dia 01: Meu Salário', 2100.00, NULL, 1, 'CASH', 'USER', FALSE, '', 3),
    ('inc-4', 'budget-2026-11', 'Dia 01: Mãe (Salário)', 2000.00, NULL, 1, 'CASH', 'MOTHER', FALSE, '', 4),
    ('inc-5', 'budget-2026-11', 'Dia 05: Mãe (Extra)', 500.00, NULL, 5, 'CASH', 'MOTHER', FALSE, '', 5),
    ('inc-6', 'budget-2026-11', 'Benefício: Vale Alimentação', 500.00, NULL, NULL, 'FOOD_VOUCHER', 'BENEFIT', TRUE, 'Cobre 100% da comida', 6);

INSERT INTO expenses (id, budget_id, description, amount, category, scope, paid, active, exclude_in_projection, note, sort_order)
VALUES
    -- Moradia, Educação & Essenciais (Subtotal: 3483.18)
    ('exp-1', 'budget-2026-11', 'Aluguel', 2300.00, 'MORADIA_ESSENCIAIS', 'UNIFIED', FALSE, TRUE, FALSE, 'Minha conta', 1),
    ('exp-2', 'budget-2026-11', 'Comida / Mercado', 500.00, 'ALIMENTACAO', 'UNIFIED', FALSE, TRUE, FALSE, '100% coberto pelo VA', 2),
    ('exp-3', 'budget-2026-11', 'Luz (Energia)', 300.00, 'MORADIA_ESSENCIAIS', 'UNIFIED', FALSE, TRUE, FALSE, 'Editável — clique no valor', 3),
    ('exp-4', 'budget-2026-11', 'Faculdade', 215.18, 'MORADIA_ESSENCIAIS', 'UNIFIED', FALSE, TRUE, FALSE, '', 4),
    ('exp-5', 'budget-2026-11', 'Internet', 120.00, 'MORADIA_ESSENCIAIS', 'UNIFIED', FALSE, TRUE, FALSE, '', 5),
    ('exp-6', 'budget-2026-11', 'TIM (Celular)', 48.00, 'MORADIA_ESSENCIAIS', 'UNIFIED', FALSE, TRUE, FALSE, '', 6),

    -- Saúde, Rotina & Assinaturas (Subtotal: 454.00)
    ('exp-7', 'budget-2026-11', 'Academia', 158.00, 'SAUDE_ROTINA', 'UNIFIED', FALSE, TRUE, FALSE, '', 7),
    ('exp-8', 'budget-2026-11', 'Dentista (Mãe)', 140.00, 'SAUDE_ROTINA', 'UNIFIED', FALSE, TRUE, FALSE, 'Conta mãe', 8),
    ('exp-9', 'budget-2026-11', 'Barbeiro', 120.00, 'SAUDE_ROTINA', 'UNIFIED', FALSE, TRUE, FALSE, '', 9),
    ('exp-10', 'budget-2026-11', 'YouTube Premium / Gemini', 36.00, 'SAUDE_ROTINA', 'UNIFIED', FALSE, TRUE, FALSE, '', 10),

    -- Compras & Parcelamentos (Subtotal: 674.90)
    ('exp-11', 'budget-2026-11', 'Stela (Mãe)', 250.00, 'COMPRAS_PARCELAMENTOS', 'UNIFIED', FALSE, TRUE, TRUE, 'Parcela 4x', 11),
    ('exp-12', 'budget-2026-11', 'Roupa Stella', 185.00, 'COMPRAS_PARCELAMENTOS', 'UNIFIED', FALSE, TRUE, FALSE, 'Parcela 9x', 12),
    ('exp-13', 'budget-2026-11', 'Joia Tia Carla', 149.90, 'COMPRAS_PARCELAMENTOS', 'UNIFIED', FALSE, TRUE, TRUE, '', 13),
    ('exp-14', 'budget-2026-11', 'Boticário', 90.00, 'COMPRAS_PARCELAMENTOS', 'UNIFIED', FALSE, TRUE, TRUE, 'Parcela 2x', 14);
