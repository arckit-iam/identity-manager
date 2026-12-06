// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.OffsetDateTime;

import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Ligne de la table {@code right_request_decision} : la décision d'un valideur sur un niveau. */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RightRequestDecisionEmbeddable {

    private String level;
    private String decidedBy;
    private boolean approved;
    private String comment;
    private OffsetDateTime decidedAt;
}
