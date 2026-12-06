// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.OffsetDateTime;

import arckit.identitymanager.domain.model.ObservedEntitlement;

/**
 * Groupe observé dans l'annuaire. {@code origin} : {@code arc-agent} (écrit par ARC), {@code external} ou absent.
 * {@code treatment} : {@code PRODUCT} (rattaché au produit {@code product}), {@code TRANSVERSAL} ou absent.
 */
public record EntitlementDto(String system, String name, String displayName, String origin, String treatment,
        String product, OffsetDateTime treatedAt, OffsetDateTime lastEventAt) {

    static EntitlementDto of(ObservedEntitlement group) {
        return new EntitlementDto(group.getSystem(), group.getName(), group.getDisplayName(), group.getOrigin(),
                group.getTreatment() == null ? null : group.getTreatment().name(), group.getProduct(),
                group.getTreatedAt(), group.getLastEventAt());
    }
}
