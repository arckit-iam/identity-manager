// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import arckit.personmanager.domain.model.RightRequest;

/**
 * Demande de droit. {@code levels} liste les valideurs exigés dans l'ordre et {@code currentLevel} celui qui est en
 * attente ({@code null} une fois la demande décidée) ; {@code drift} désigne l'écart régularisé, s'il y en a un ;
 * {@code assignmentId} est l'assignation créée une fois la demande acceptée.
 */
public record RightRequestDto(Long id, String employeeId, Long contractId, String activity, String role,
        String accountType, String reason, LocalDate startDate, LocalDate endDate, String status,
        String requestedBy, List<String> levels, String currentLevel, List<DecisionDto> decisions, DriftRefDto drift,
        Long assignmentId, OffsetDateTime createdAt, OffsetDateTime decidedAt) {

    public record DecisionDto(String level, String decidedBy, boolean approved, String comment,
            OffsetDateTime decidedAt) {
    }

    public record DriftRefDto(String system, String entitlement, String member) {
    }

    static RightRequestDto of(RightRequest r) {
        return new RightRequestDto(r.getId(), r.getEmployeeId(), r.getContractId(), r.getActivity(), r.getRole(),
                r.getAccountType(), r.getReason(), r.getStartDate(), r.getEndDate(), r.getStatus().name(),
                r.getRequestedBy(), r.getLevels().stream().map(Enum::name).toList(),
                r.currentLevel() == null ? null : r.currentLevel().name(),
                r.getDecisions().stream().map(d -> new DecisionDto(d.level().name(), d.decidedBy(), d.approved(),
                        d.comment(), d.decidedAt())).toList(),
                r.getDriftSystem() == null ? null
                        : new DriftRefDto(r.getDriftSystem(), r.getDriftEntitlement(), r.getDriftMember()),
                r.getAssignmentId(), r.getCreatedAt(), r.getDecidedAt());
    }
}
