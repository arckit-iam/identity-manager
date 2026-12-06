-- Identifiant metier d'un contrat : la reference que lui donne son systeme d'origine (RH, achats...), et ce systeme.
-- Prolonger, raccourcir ou corriger un contrat ne change pas sa reference ; un nouveau contrat en a une nouvelle.
-- La cle metier (source, reference) est unique dans une societe ; sans source, la reference l'est seule.
ALTER TABLE contract ADD COLUMN reference VARCHAR(100);
ALTER TABLE contract ADD COLUMN source    VARCHAR(100);

-- Contrats existants : une reference deduite de l'identifiant technique, a remplacer par celle du systeme d'origine.
UPDATE contract SET reference = 'CT-' || id WHERE reference IS NULL;

ALTER TABLE contract ALTER COLUMN reference SET NOT NULL;

CREATE UNIQUE INDEX uq_contract_reference ON contract (company, COALESCE(source, ''), reference);
