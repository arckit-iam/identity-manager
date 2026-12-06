// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;

import lombok.Data;

/** Dernier état connu d'un groupe de l'annuaire, déduit des événements de {@code arc.sync.entitlement}. */
@Data
public class ObservedEntitlement {

    Long id;
    String system;
    String name;
    String displayName;
    String externalId;
    String type;
    /** Origine du dernier événement : {@code arc-agent} (écrit par ARC), {@code external}, ou {@code null} (inconnue). */
    String origin;
    /** {@code true} : le groupe n'existe plus dans l'annuaire. */
    boolean deleted;
    String lastEventId;
    String lastEventType;
    OffsetDateTime lastEventAt;
    OffsetDateTime firstSeenAt;
}
