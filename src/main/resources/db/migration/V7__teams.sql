-- Equipes : regroupements d'identites, eventuellement hierarchiques (service, direction, entite).
-- L'appartenance est une donnee du referentiel : elle ne produit aucun ordre vers un annuaire.
-- Le nom identifie l'equipe et ne change pas.
CREATE TABLE team (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    parent_id   BIGINT REFERENCES team (id),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT team_name_unique UNIQUE (name),
    CONSTRAINT team_not_own_parent CHECK (parent_id IS NULL OR parent_id <> id)
);

CREATE INDEX idx_team_parent ON team (parent_id);

-- Membres : une identite peut appartenir a plusieurs equipes.
CREATE TABLE team_member (
    team_id     BIGINT NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    identity_id BIGINT NOT NULL REFERENCES identity (id) ON DELETE CASCADE,
    PRIMARY KEY (team_id, identity_id)
);

CREATE INDEX idx_team_member_identity ON team_member (identity_id);

-- Responsables : il n'est pas necessaire d'etre membre pour diriger une equipe.
CREATE TABLE team_manager (
    team_id     BIGINT NOT NULL REFERENCES team (id) ON DELETE CASCADE,
    identity_id BIGINT NOT NULL REFERENCES identity (id) ON DELETE CASCADE,
    PRIMARY KEY (team_id, identity_id)
);

CREATE INDEX idx_team_manager_identity ON team_manager (identity_id);
