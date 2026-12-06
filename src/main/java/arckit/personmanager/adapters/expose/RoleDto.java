// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Rôle exposé. {@code accountType} est le type de compte délivré (son annuaire en découle) ; {@code lifecycle} porte la
 * règle de cycle de vie du compte telle que saisie : une valeur absente prend son défaut. {@code validationLevels}
 * liste dans l'ordre les valideurs ({@code TEAM_MANAGER}, {@code PUBLISHER}, {@code ADMIN}) des demandes de ce rôle ;
 * vide : acceptées sans validation.
 */
public record RoleDto(String name, String description, String scope, List<EntitlementDto> entitlements,
        OffsetDateTime createdAt, String accountType, LifecycleDto lifecycle, List<String> validationLevels) {

    public record EntitlementDto(String system, String name) {
    }

    /** Jours autour des dates de droit : création et activation avant le début, désactivation et suppression après la fin. */
    public record LifecycleDto(Integer createLeadDays, Integer enableLeadDays, Integer disableDelayDays,
            Integer deleteDelayDays) {
    }
}
