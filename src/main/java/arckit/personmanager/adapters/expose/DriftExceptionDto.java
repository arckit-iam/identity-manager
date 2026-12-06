// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.OffsetDateTime;

import arckit.personmanager.domain.model.ObservedMembership;

/** Écart accepté en exception : l'appartenance reste en l'état, avec le motif, l'auteur et la date de la décision. */
public record DriftExceptionDto(String system, String entitlement, String member, String reason, String decidedBy,
        OffsetDateTime decidedAt) {

    static DriftExceptionDto of(ObservedMembership m) {
        return new DriftExceptionDto(m.getSystem(), m.getEntitlement(), m.getMember(), m.getExceptionReason(),
                m.getExceptionBy(), m.getExceptionAt());
    }
}
