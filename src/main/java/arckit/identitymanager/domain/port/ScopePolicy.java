// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import arckit.identitymanager.domain.model.Scope;

/**
 * Cohérence entre le niveau d'un rôle et le type de compte qui le reçoit (par exemple TIER0 : compte {@code admin}
 * uniquement). La table est portée par la configuration du déploiement.
 */
public interface ScopePolicy {

    /** Vrai si un rôle de ce niveau peut être délivré sur ce type de compte. */
    boolean allows(Scope scope, String accountType);
}
