-- Entreprises (document 18 d'arc-docs) : chaque ligne appartient a une entreprise. Les donnees existantes
-- passent dans l'entreprise 'default', celle d'un deploiement mono-entreprise (claim company absent du jeton).
-- Les cles metier ne sont plus uniques que par entreprise.
ALTER TABLE identity         ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE account          ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE contract         ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE role             ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE activity         ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE assignment       ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE effective_right  ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';
ALTER TABLE team             ADD COLUMN company VARCHAR(40) NOT NULL DEFAULT 'default';

ALTER TABLE identity DROP CONSTRAINT identity_employee_id_key;
ALTER TABLE identity ADD CONSTRAINT identity_company_employee_id_unique UNIQUE (company, employee_id);

ALTER TABLE account DROP CONSTRAINT account_identifier_key;
ALTER TABLE account ADD CONSTRAINT account_company_identifier_unique UNIQUE (company, identifier);

ALTER TABLE role DROP CONSTRAINT role_name_unique;
ALTER TABLE role ADD CONSTRAINT role_company_name_unique UNIQUE (company, name);

ALTER TABLE activity DROP CONSTRAINT activity_name_unique;
ALTER TABLE activity ADD CONSTRAINT activity_company_name_unique UNIQUE (company, name);

ALTER TABLE team DROP CONSTRAINT team_name_unique;
ALTER TABLE team ADD CONSTRAINT team_company_name_unique UNIQUE (company, name);

CREATE INDEX idx_contract_company        ON contract (company);
CREATE INDEX idx_assignment_company      ON assignment (company);
CREATE INDEX idx_effective_right_company ON effective_right (company);
