// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

/** Origine d'un compte connu d'person-manager. */
public enum AccountSource {
    /** Créé par l'API (et provisionné via arc-publisher). */
    API,
    /** Découvert dans les événements consolidés (arc.sync.identity). */
    DISCOVERED,
    /** Provisionné automatiquement parce qu'une assignation exige ce type de compte ; supprimé avec la dernière. */
    ACTIVITY
}
