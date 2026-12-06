-- Traitement d'un groupe cree hors ARC (orphelin) : rattache a un produit (PRODUCT, ou il devient un profil dans
-- product-manager) ou declare transverse a l'entreprise (TRANSVERSAL). Un groupe traite n'est plus un ecart.
ALTER TABLE directory_entitlement ADD COLUMN treatment  VARCHAR(20);
ALTER TABLE directory_entitlement ADD COLUMN product    VARCHAR(255);
ALTER TABLE directory_entitlement ADD COLUMN treated_at TIMESTAMPTZ;
