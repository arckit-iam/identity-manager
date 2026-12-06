-- Etat observe de l'annuaire (groupes et appartenances), alimente par arc.sync.entitlement et arc.sync.assignment.
--
-- directory_entitlement : dernier etat connu d'un groupe (cree, modifie ou supprime).
-- directory_membership  : dernier etat connu de l'appartenance d'un membre a un groupe (ajoute ou retire).
-- origin                : arc-agent (ecrit par ARC), external (ecrit hors ARC) ou NULL (l'agent ne le renseigne pas).
-- Ces tables servent a reperer les ecarts entre l'annuaire et ce qu'ARC justifie (GET /drifts) ; elles ne
-- commandent aucun ordre.
CREATE TABLE directory_entitlement (
    id             BIGSERIAL PRIMARY KEY,
    company        VARCHAR(40)  NOT NULL DEFAULT 'default',
    system         VARCHAR(255) NOT NULL,
    name           VARCHAR(255) NOT NULL,
    display_name   VARCHAR(255),
    external_id    VARCHAR(255),
    type           VARCHAR(50),
    origin         VARCHAR(30),
    deleted        BOOLEAN      NOT NULL DEFAULT FALSE,
    last_event_id  VARCHAR(255),
    last_event_type VARCHAR(30),
    last_event_at  TIMESTAMPTZ  NOT NULL,
    first_seen_at  TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX directory_entitlement_unique
    ON directory_entitlement (company, lower(system), lower(name));

CREATE TABLE directory_membership (
    id                  BIGSERIAL PRIMARY KEY,
    company             VARCHAR(40)  NOT NULL DEFAULT 'default',
    system              VARCHAR(255) NOT NULL,
    member              VARCHAR(500) NOT NULL,
    member_display_name VARCHAR(255),
    entitlement         VARCHAR(255) NOT NULL,
    origin              VARCHAR(30),
    present             BOOLEAN      NOT NULL,
    last_event_id       VARCHAR(255),
    last_event_type     VARCHAR(30),
    last_event_at       TIMESTAMPTZ  NOT NULL
);

CREATE UNIQUE INDEX directory_membership_unique
    ON directory_membership (company, lower(system), lower(member), lower(entitlement));

CREATE INDEX idx_directory_membership_company ON directory_membership (company);
