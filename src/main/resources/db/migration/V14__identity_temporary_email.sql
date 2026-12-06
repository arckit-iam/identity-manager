-- Adresse temporaire d'une identite : l'entreprise cliente n'a pas toujours cree la messagerie d'une nouvelle personne.
-- Les identifiants de ses comptes sont envoyes a l'adresse d'entreprise (email) si elle existe, sinon a cette adresse
-- temporaire, sinon a son responsable. Une fois la messagerie creee, l'entreprise renseigne email et vide celle-ci.
ALTER TABLE identity ADD COLUMN temporary_email VARCHAR(255);
