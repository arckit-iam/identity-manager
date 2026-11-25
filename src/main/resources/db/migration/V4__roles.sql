-- Roles : ensembles de droits (groupes d'annuaire), definis ici et assignes aux identites par les activites.
-- Le nom identifie le role et ne change pas ; le niveau (scope) est declare a la creation.
CREATE TABLE role (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    scope       VARCHAR(10)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT role_name_unique UNIQUE (name),
    CONSTRAINT role_scope_valid CHECK (scope IN ('TIER0', 'TIER1', 'TIER2'))
);

-- Droits d'un role : systeme cible + nom du groupe. Un droit peut figurer dans plusieurs roles.
CREATE TABLE role_entitlement (
    role_id          BIGINT       NOT NULL REFERENCES role (id) ON DELETE CASCADE,
    target_system    VARCHAR(255) NOT NULL,
    entitlement_name VARCHAR(255) NOT NULL,
    PRIMARY KEY (role_id, target_system, entitlement_name)
);

CREATE INDEX idx_role_entitlement_entitlement ON role_entitlement (target_system, entitlement_name);
