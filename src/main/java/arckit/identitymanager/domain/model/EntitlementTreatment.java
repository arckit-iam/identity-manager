// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

/** Traitement d'un groupe créé hors ARC : ce qu'un administrateur a décidé d'en faire. */
public enum EntitlementTreatment {
    /** Rattaché à un produit : il y est devenu un profil (adopté dans {@code product-manager}). */
    PRODUCT,
    /** Entité transverse de l'entreprise, sans produit : un rôle peut l'utiliser directement. */
    TRANSVERSAL
}
