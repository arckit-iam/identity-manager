// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * Demande de droit : une activité ou un rôle (assigné directement, avec un motif) pour une personne, sur l'un de ses
 * contrats. Elle franchit dans l'ordre les niveaux de validation exigés par le rôle ; sans niveau elle est acceptée
 * aussitôt. Une demande peut régulariser un écart de l'annuaire (membre et groupe observés).
 */
@Data
public class RightRequest {

    Long id;
    String employeeId;
    Long contractId;
    /** Activité demandée ; exclusif avec {@code role}. */
    String activity;
    /** Rôle demandé ; exclusif avec {@code activity}. */
    String role;
    /** Type de compte qui reçoit le rôle ({@code role} uniquement). */
    String accountType;
    String reason;
    LocalDate startDate;
    LocalDate endDate;
    RequestStatus status = RequestStatus.PENDING;
    /** Identifiant de connexion de l'auteur de la demande. */
    String requestedBy;
    /** Valideurs exigés, dans l'ordre. */
    List<ValidationLevel> levels = new ArrayList<>();
    /** Rang, dans {@code levels}, du niveau en attente. */
    int levelIndex;
    List<RequestDecision> decisions = new ArrayList<>();
    /** Écart régularisé : système, groupe et membre observés ({@code null} : demande sans écart). */
    String driftSystem;
    String driftEntitlement;
    String driftMember;
    /** Assignation créée une fois la demande acceptée. */
    Long assignmentId;
    OffsetDateTime createdAt;
    OffsetDateTime decidedAt;

    /** Niveau en attente de décision ({@code null} si la demande n'est plus en attente). */
    public ValidationLevel currentLevel() {
        return status == RequestStatus.PENDING && levelIndex < levels.size() ? levels.get(levelIndex) : null;
    }
}
