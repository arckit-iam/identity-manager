-- Role : type de compte delivre (l'annuaire cible en decoule) et regle de cycle de vie du compte, en jours autour des
-- dates de droit : creation x jours avant le debut, activation y jours avant (defaut x), desactivation a jours apres la
-- fin (defaut b), suppression b jours apres la fin (defaut 0). Une valeur nulle prend son defaut.
ALTER TABLE role ADD COLUMN account_type        VARCHAR(100);
ALTER TABLE role ADD COLUMN create_lead_days    INTEGER;
ALTER TABLE role ADD COLUMN enable_lead_days    INTEGER;
ALTER TABLE role ADD COLUMN disable_delay_days  INTEGER;
ALTER TABLE role ADD COLUMN delete_delay_days   INTEGER;

ALTER TABLE role ADD CONSTRAINT role_lifecycle_valid CHECK (
    (create_lead_days   IS NULL OR create_lead_days   BETWEEN 0 AND 3650) AND
    (enable_lead_days   IS NULL OR enable_lead_days   BETWEEN 0 AND 3650) AND
    (disable_delay_days IS NULL OR disable_delay_days BETWEEN 0 AND 3650) AND
    (delete_delay_days  IS NULL OR delete_delay_days  BETWEEN 0 AND 3650));

-- Compte : activation differee et desactivation planifiee. Sans date d'activation le compte est actif des sa creation ;
-- sans date de desactivation il est supprime sans passer par l'etat desactive. end_date reste le dernier jour d'existence.
ALTER TABLE account ADD COLUMN enable_date      DATE;
ALTER TABLE account ADD COLUMN disable_date     DATE;
ALTER TABLE account ADD COLUMN enable_order_id  UUID;
ALTER TABLE account ADD COLUMN disable_order_id UUID;