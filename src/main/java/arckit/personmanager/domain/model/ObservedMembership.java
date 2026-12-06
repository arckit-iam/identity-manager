// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.OffsetDateTime;

import lombok.Data;

/** Dernier état connu de l'appartenance d'un membre à un groupe, déduit des événements de {@code arc.sync.assignment}. */
@Data
public class ObservedMembership {

    Long id;
    String system;
    /** Membre tel que l'agent le désigne (DN, identifiant technique). */
    String member;
    String memberDisplayName;
    /** Nom du groupe. */
    String entitlement;
    /** Origine du dernier événement : {@code arc-agent}, {@code external}, ou {@code null} (inconnue). */
    String origin;
    /** {@code true} : le membre fait partie du groupe ; {@code false} : il en a été retiré. */
    boolean present;
    String lastEventId;
    String lastEventType;
    OffsetDateTime lastEventAt;
    /** Motif d'acceptation de l'écart en exception ({@code null} : pas d'exception) ; l'écart n'est plus signalé. */
    String exceptionReason;
    String exceptionBy;
    OffsetDateTime exceptionAt;
}
