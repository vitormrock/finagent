CREATE TABLE monthly_budgets (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    year_month VARCHAR(7) NOT NULL UNIQUE
);

CREATE TABLE incomes (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    budget_id VARCHAR(64) NOT NULL,
    description VARCHAR(160) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    original_amount NUMERIC(12, 2),
    receipt_day INTEGER,
    type VARCHAR(32) NOT NULL,
    owner VARCHAR(32) NOT NULL,
    received BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(255) NOT NULL DEFAULT '',
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_incomes_budget FOREIGN KEY (budget_id) REFERENCES monthly_budgets (id) ON DELETE CASCADE
);

CREATE INDEX idx_incomes_budget_id ON incomes (budget_id);

CREATE TABLE expenses (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    budget_id VARCHAR(64) NOT NULL,
    description VARCHAR(160) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    category VARCHAR(40) NOT NULL,
    scope VARCHAR(32) NOT NULL,
    paid BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    exclude_in_projection BOOLEAN NOT NULL DEFAULT FALSE,
    note VARCHAR(255) NOT NULL DEFAULT '',
    sort_order INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT fk_expenses_budget FOREIGN KEY (budget_id) REFERENCES monthly_budgets (id) ON DELETE CASCADE
);

CREATE INDEX idx_expenses_budget_id ON expenses (budget_id);
