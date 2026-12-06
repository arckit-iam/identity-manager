// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;

/** Événement de {@code arc.sync.assignment} : un membre ajouté à un groupe de l'annuaire ou retiré de ce groupe. */
public record MembershipObservation(String eventId, String eventType, String system, String member,
        String memberDisplayName, String entitlement, String origin, OffsetDateTime timestamp) {
}
