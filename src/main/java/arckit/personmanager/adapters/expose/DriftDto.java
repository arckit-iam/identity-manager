// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.OffsetDateTime;
import java.util.List;

import arckit.personmanager.domain.model.Drift;

/**
 * Écart entre l'annuaire et ARC. {@code kind} : {@code UNMANAGED_ENTITLEMENT}, {@code DELETED_ENTITLEMENT},
 * {@code UNJUSTIFIED_MEMBERSHIP} ou {@code REMOVED_MEMBERSHIP}. {@code member}, {@code account} et {@code employeeId}
 * sont absents pour un écart sur un groupe ; {@code roles} liste les rôles qui référencent le groupe.
 * {@code requestId} : demande de droit en attente qui régularise l'écart ({@code null} : aucune).
 */
public record DriftDto(String kind, String system, String entitlement, String member, String account,
        String employeeId, List<String> roles, String origin, OffsetDateTime detectedAt, Long requestId) {

    static DriftDto of(Drift drift, Long requestId) {
        return new DriftDto(drift.kind().name(), drift.system(), drift.entitlement(), drift.member(),
                drift.account(), drift.employeeId(), drift.roles(), drift.origin(), drift.detectedAt(), requestId);
    }
}
