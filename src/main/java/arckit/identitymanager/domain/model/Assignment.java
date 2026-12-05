// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import lombok.Data;

/**
 * Assignation : une activité (ou, par exception, un rôle sur un type de compte) portée par un contrat d'une
 * identité. Ses jours de validité sont bornés par ceux du contrat ; {@code startDate} et {@code endDate} ne peuvent
 * que les resserrer.
 */
@Data
public class Assignment {

    Long id;
    String employeeId;
    Long contractId;
    AssignmentSource source;
    /** Activité assignée ({@code ACTIVITY}). */
    String activity;
    /** Rôle assigné directement ({@code DIRECT}). */
    String role;
    /** Type de compte qui reçoit le rôle ({@code DIRECT}). */
    String accountType;
    /** Motif de l'exception ({@code DIRECT}). */
    String reason;
    LocalDate startDate;
    LocalDate endDate;
    OffsetDateTime createdAt;
}
