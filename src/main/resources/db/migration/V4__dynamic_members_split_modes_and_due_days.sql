ALTER TABLE family_users
    ADD COLUMN split_mode VARCHAR(32) NOT NULL DEFAULT 'CAIXA_UNICO';

CREATE TABLE family_members (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    name VARCHAR(100) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_family_members_user FOREIGN KEY (user_id) REFERENCES family_users (id) ON DELETE CASCADE
);

CREATE INDEX idx_family_members_user_id ON family_members (user_id);

-- Moradores iniciais da conta técnica do cenário oficial 11/26
INSERT INTO family_members (id, user_id, name, sort_order, active)
VALUES
    ('mbr-cenario-user', 'user-cenario-11-26', 'Você', 1, TRUE),
    ('mbr-cenario-mother', 'user-cenario-11-26', 'Mãe', 2, TRUE);

-- Migra moradores de eventuais contas familiares criadas antes da V4
INSERT INTO family_members (id, user_id, name, sort_order, active)
SELECT 'mbr-' || id || '-1', id, display_name, 1, TRUE
FROM family_users
WHERE id <> 'user-cenario-11-26';

INSERT INTO family_members (id, user_id, name, sort_order, active)
SELECT 'mbr-' || id || '-2', id, partner_name, 2, TRUE
FROM family_users
WHERE id <> 'user-cenario-11-26' AND partner_name IS NOT NULL AND TRIM(partner_name) <> '';

ALTER TABLE incomes
    ADD COLUMN member_id VARCHAR(64);

ALTER TABLE incomes
    ADD CONSTRAINT fk_incomes_member FOREIGN KEY (member_id) REFERENCES family_members (id) ON DELETE SET NULL;

CREATE INDEX idx_incomes_member_id ON incomes (member_id);

-- Associa entradas existentes do cenário 11/26 aos respectivos moradores (VA permanece NULL = "Da Casa")
UPDATE incomes SET member_id = 'mbr-cenario-user' WHERE budget_id = 'budget-2026-11' AND owner = 'USER';
UPDATE incomes SET member_id = 'mbr-cenario-mother' WHERE budget_id = 'budget-2026-11' AND owner = 'MOTHER';

ALTER TABLE expenses
    ADD COLUMN member_id VARCHAR(64);

ALTER TABLE expenses
    ADD COLUMN due_day INTEGER;

ALTER TABLE expenses
    ADD COLUMN recurring BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE expenses
    ADD CONSTRAINT fk_expenses_member FOREIGN KEY (member_id) REFERENCES family_members (id) ON DELETE SET NULL;

CREATE INDEX idx_expenses_member_id ON expenses (member_id);

-- Parcelamentos temporários que terminam na projeção não são contas fixas mensais
UPDATE expenses SET recurring = FALSE WHERE exclude_in_projection = TRUE;
