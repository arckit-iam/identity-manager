// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.service;

import java.util.List;

import arckit.personmanager.domain.model.AccountLifecycle;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.ValidationLevel;

/** Gestion des rôles : définition d'ensembles de droits réutilisables par les activités et les assignations. */
public interface RoleManager {

    List<Role> getRoles();

    Role getRole(String name);

    /** Crée un rôle sans type de compte : le type est choisi à chaque assignation. */
    default Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements) {
        return createRole(name, description, scope, entitlements, null, AccountLifecycle.DEFAULT);
    }

    /**
     * @param name identifiant du rôle (minuscules, chiffres, {@code . _ -})
     * @param scope TIER0, TIER1 ou TIER2
     * @param entitlements au moins un droit, sans doublon
     * @param accountType type de compte utilisateur délivré (son annuaire en découle), ou {@code null} pour le choisir à
     *        chaque assignation ; il doit pouvoir porter au moins un droit du rôle
     * @param lifecycle règle de cycle de vie du compte (création et activation anticipées, désactivation et suppression différées)
     */
    default Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle) {
        return createRole(name, description, scope, entitlements, accountType, lifecycle, List.of());
    }

    /**
     * Comme ci-dessus, avec les niveaux de validation (facultatifs, dans l'ordre, sans doublon) que doit franchir toute
     * demande de ce rôle avant d'être acceptée ; {@code null} ou vide : aucune validation.
     */
    Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle, List<ValidationLevel> validationLevels);

    /** Met à jour description, niveau et droits en conservant le type de compte et la règle du rôle. */
    default Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements) {
        Role current = getRole(name);
        return updateRole(name, description, scope, entitlements, current.getAccountType(), current.getLifecycle());
    }

    /** Remplace la description, le niveau, les droits, le type de compte et la règle du rôle ; le nom et les niveaux de validation ne changent pas. */
    default Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle) {
        return updateRole(name, description, scope, entitlements, accountType, lifecycle,
                getRole(name).getValidationLevels());
    }

    /** Remplace aussi les niveaux de validation du rôle. */
    Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle, List<ValidationLevel> validationLevels);

    void deleteRole(String name);
}
