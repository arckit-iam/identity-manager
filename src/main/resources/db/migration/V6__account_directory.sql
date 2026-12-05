-- Annuaire cible d'un compte (identifiant du catalogue, ex. ad://AD01). Nul : compte decouvert ou anterieur a cette
-- colonne, qui suit l'annuaire par defaut du deploiement.
ALTER TABLE account ADD COLUMN directory VARCHAR(255);

CREATE INDEX idx_account_directory ON account (directory);
