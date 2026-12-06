// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

/** État d'une demande de droit. */
public enum RequestStatus {
    /** En attente d'un niveau de validation. */
    PENDING,
    /** Tous les niveaux ont validé : l'assignation est créée. */
    APPROVED,
    /** Un valideur a refusé. */
    REJECTED,
    /** Retirée par son auteur ou par un administrateur avant la décision finale. */
    CANCELLED
}
