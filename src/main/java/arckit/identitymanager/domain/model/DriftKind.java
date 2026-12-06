// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

/** Nature d'un écart entre l'annuaire et ARC. */
public enum DriftKind {
    /** Groupe créé dans l'annuaire en dehors d'ARC et qu'aucun rôle ne référence. */
    UNMANAGED_ENTITLEMENT,
    /** Groupe d'un rôle supprimé de l'annuaire en dehors d'ARC. */
    DELETED_ENTITLEMENT,
    /** Membre ajouté en dehors d'ARC à un groupe d'un rôle, sans droit qui le justifie. */
    UNJUSTIFIED_MEMBERSHIP,
    /** Membre retiré en dehors d'ARC d'un groupe que l'un de ses droits lui donne. */
    REMOVED_MEMBERSHIP
}
