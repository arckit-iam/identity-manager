// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;

/** Événement de {@code arc.sync.entitlement} : un groupe de l'annuaire créé, modifié ou supprimé. */
public record EntitlementObservation(String eventId, String eventType, String system, String name,
        String displayName, String externalId, String type, String origin, OffsetDateTime timestamp) {
}
