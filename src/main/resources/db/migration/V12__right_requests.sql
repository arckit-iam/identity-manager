-- Niveaux de validation d'un role (facultatifs) : liste ordonnee de valideurs separes par des virgules
-- (TEAM_MANAGER, PUBLISHER, ADMIN). Vide : une demande de ce role est acceptee sans validation.
ALTER TABLE role ADD COLUMN validation_levels VARCHAR(100);

-- Ecart accepte en exception : l'appartenance reste telle quelle, l'ecart n'est plus signale (motif trace).
ALTER TABLE directory_membership ADD COLUMN exception_reason VARCHAR(500);
ALTER TABLE directory_membership ADD COLUMN exception_by     VARCHAR(255);
ALTER TABLE directory_membership ADD COLUMN exception_at     TIMESTAMPTZ;

-- Demande de droit : une activite ou un role pour une personne, soumise aux niveaux de validation du role
-- (ou, pour une activite, de ses roles). Elle peut regulariser un ecart de l'annuaire (drift_*).
-- levels : valideurs requis dans l'ordre ; level_index : rang du niveau en attente.
CREATE TABLE right_request (
    id                BIGSERIAL PRIMARY KEY,
    company           VARCHAR(40)  NOT NULL DEFAULT 'default',
    employee_id       VARCHAR(100) NOT NULL,
    contract_id       BIGINT       NOT NULL,
    activity_name     VARCHAR(100),
    role_name         VARCHAR(100),
    account_type      VARCHAR(100),
    reason            VARCHAR(500) NOT NULL,
    start_date        DATE,
    end_date          DATE,
    status            VARCHAR(20)  NOT NULL,
    requested_by      VARCHAR(255) NOT NULL,
    levels            VARCHAR(100),
    level_index       INTEGER      NOT NULL DEFAULT 0,
    drift_system      VARCHAR(255),
    drift_entitlement VARCHAR(255),
    drift_member      VARCHAR(500),
    assignment_id     BIGINT,
    created_at        TIMESTAMPTZ  NOT NULL,
    decided_at        TIMESTAMPTZ,
    CONSTRAINT right_request_target CHECK ((activity_name IS NULL) <> (role_name IS NULL))
);

CREATE INDEX idx_right_request_company  ON right_request (company);
CREATE INDEX idx_right_request_status   ON right_request (company, status);
CREATE INDEX idx_right_request_employee ON right_request (company, employee_id);

CREATE TABLE right_request_decision (
    request_id  BIGINT       NOT NULL REFERENCES right_request (id) ON DELETE CASCADE,
    level       VARCHAR(20)  NOT NULL,
    decided_by  VARCHAR(255) NOT NULL,
    approved    BOOLEAN      NOT NULL,
    comment     VARCHAR(500),
    decided_at  TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_right_request_decision ON right_request_decision (request_id);
