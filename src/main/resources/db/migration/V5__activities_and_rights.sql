-- Activites, assignations et droits effectifs.
--
-- activity / activity_line : une activite regroupe des roles, chacun sur un type de compte (ex. admin, standard).
-- assignment               : une activite (ou, par exception, un role direct avec motif) portee par un CONTRAT.
--                            Elle disparait avec le contrat ; ses dates ne font que resserrer celles du contrat.
-- effective_right          : droit calcule sur la frise des contrats = un role sur un compte pendant une periode
--                            (union des assignations qui le justifient), avec les ordres emis pour lui.
CREATE TABLE activity (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT activity_name_unique UNIQUE (name)
);

CREATE TABLE activity_line (
    activity_id  BIGINT       NOT NULL REFERENCES activity (id) ON DELETE CASCADE,
    role_name    VARCHAR(100) NOT NULL,
    account_type VARCHAR(100) NOT NULL,
    PRIMARY KEY (activity_id, role_name, account_type)
);

CREATE INDEX idx_activity_line_role ON activity_line (role_name);

CREATE TABLE assignment (
    id            BIGSERIAL PRIMARY KEY,
    identity_id   BIGINT       NOT NULL REFERENCES identity (id) ON DELETE CASCADE,
    contract_id   BIGINT       NOT NULL REFERENCES contract (id) ON DELETE CASCADE,
    source        VARCHAR(20)  NOT NULL,
    activity_name VARCHAR(100),
    role_name     VARCHAR(100),
    account_type  VARCHAR(100),
    reason        VARCHAR(500),
    start_date    DATE,
    end_date      DATE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT assignment_source_valid CHECK (source IN ('ACTIVITY', 'DIRECT')),
    CONSTRAINT assignment_target CHECK (
        (source = 'ACTIVITY' AND activity_name IS NOT NULL)
        OR (source = 'DIRECT' AND role_name IS NOT NULL AND account_type IS NOT NULL AND reason IS NOT NULL)),
    CONSTRAINT assignment_period CHECK (start_date IS NULL OR end_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_assignment_identity ON assignment (identity_id);
CREATE INDEX idx_assignment_contract ON assignment (contract_id);
CREATE INDEX idx_assignment_activity ON assignment (activity_name);
CREATE INDEX idx_assignment_role ON assignment (role_name);

CREATE TABLE effective_right (
    id                 BIGSERIAL PRIMARY KEY,
    identity_id        BIGINT       NOT NULL REFERENCES identity (id) ON DELETE CASCADE,
    role_name          VARCHAR(100) NOT NULL,
    account_type       VARCHAR(100) NOT NULL,
    account_identifier VARCHAR(255) NOT NULL,
    start_date         DATE         NOT NULL,
    end_date           DATE,
    add_order_ids      JSONB        NOT NULL DEFAULT '[]'::jsonb,
    remove_order_ids   JSONB        NOT NULL DEFAULT '[]'::jsonb,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT effective_right_period CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_effective_right_identity ON effective_right (identity_id);
