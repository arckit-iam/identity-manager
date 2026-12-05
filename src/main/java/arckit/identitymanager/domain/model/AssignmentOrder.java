// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Ordre d'appartenance : ajout ou retrait d'un compte dans un groupe d'annuaire (un droit d'un rôle), exécuté à
 * {@code executeAt}. Comme pour les comptes, le manager ignore le rangement dans l'annuaire : il transmet le type de compte.
 */
public record AssignmentOrder(
        UUID id,
        Action action,
        String account,
        String accountType,
        EntitlementRef entitlement,
        OffsetDateTime executeAt,
        String correlationId) {

    public enum Action {
        ADD, REMOVE
    }
}
