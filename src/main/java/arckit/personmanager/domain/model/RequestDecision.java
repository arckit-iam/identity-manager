// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.OffsetDateTime;

/** Décision d'un valideur sur le niveau en attente d'une demande. */
public record RequestDecision(ValidationLevel level, String decidedBy, boolean approved, String comment,
        OffsetDateTime decidedAt) {
}
