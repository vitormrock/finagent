CREATE TABLE family_users (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    username VARCHAR(80) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    display_name VARCHAR(100) NOT NULL DEFAULT 'Você',
    partner_name VARCHAR(100) NOT NULL DEFAULT 'Mãe',
    union_terms_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    union_terms_accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_family_users_username UNIQUE (username)
);

-- Conta técnica exclusiva para preservar o contrato histórico da migration V2 (cenário 11/26).
-- Novos usuários e famílias cadastradas começam 100% zerados, sem nenhum seed copiado.
INSERT INTO family_users (
    id,
    username,
    password_hash,
    display_name,
    partner_name,
    union_terms_accepted,
    union_terms_accepted_at
) VALUES (
    'user-cenario-11-26',
    'cenario_11_26',
    '$2a$10$7EqJtq98hPqEX7fNZaFWoOHi6M1M8P1B9tH8G6rL9c1R8x0vV6K2e',
    'Você',
    'Mãe',
    TRUE,
    CURRENT_TIMESTAMP
);

ALTER TABLE incomes DROP CONSTRAINT fk_incomes_budget;
ALTER TABLE expenses DROP CONSTRAINT fk_expenses_budget;

CREATE TABLE monthly_budgets_v3 (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    year_month VARCHAR(7) NOT NULL,
    CONSTRAINT fk_budgets_user FOREIGN KEY (user_id) REFERENCES family_users (id) ON DELETE CASCADE,
    CONSTRAINT uq_budgets_user_period UNIQUE (user_id, year_month)
);

INSERT INTO monthly_budgets_v3 (id, user_id, year_month)
SELECT id, 'user-cenario-11-26', year_month FROM monthly_budgets;

DROP TABLE monthly_budgets;
ALTER TABLE monthly_budgets_v3 RENAME TO monthly_budgets;

CREATE INDEX idx_budgets_user_id ON monthly_budgets (user_id);

ALTER TABLE incomes
    ADD CONSTRAINT fk_incomes_budget FOREIGN KEY (budget_id) REFERENCES monthly_budgets (id) ON DELETE CASCADE;

ALTER TABLE expenses
    ADD CONSTRAINT fk_expenses_budget FOREIGN KEY (budget_id) REFERENCES monthly_budgets (id) ON DELETE CASCADE;
