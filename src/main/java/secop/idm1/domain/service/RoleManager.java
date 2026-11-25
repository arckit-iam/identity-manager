// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.domain.service;

import java.util.List;

import secop.idm1.domain.model.EntitlementRef;
import secop.idm1.domain.model.Role;

/** Gestion des rôles : définition d'ensembles de droits réutilisables par les activités et les assignations. */
public interface RoleManager {

    List<Role> getRoles();

    Role getRole(String name);

    /**
     * @param name identifiant du rôle (minuscules, chiffres, {@code . _ -})
     * @param scope TIER0, TIER1 ou TIER2
     * @param entitlements au moins un droit, sans doublon
     */
    Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements);

    /** Remplace la description, le niveau et les droits du rôle ; le nom ne change pas. */
    Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements);

    void deleteRole(String name);
}
