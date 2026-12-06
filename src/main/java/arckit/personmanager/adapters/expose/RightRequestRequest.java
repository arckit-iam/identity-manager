// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.LocalDate;

import arckit.personmanager.domain.service.RequestManager;

/**
 * Corps de création d'une demande de droit : un rôle (avec son type de compte éventuel) ou une activité, pour une
 * personne. Pour régulariser un écart, {@code drift} désigne le système, le groupe et le membre observés.
 */
public record RightRequestRequest(String employeeId, Long contractId, String activity, String role,
        String accountType, String reason, LocalDate startDate, LocalDate endDate,
        RightRequestDto.DriftRefDto drift) {

    RequestManager.NewRequest toCommand() {
        return new RequestManager.NewRequest(employeeId, contractId, activity, role, accountType, reason, startDate,
                endDate, drift == null ? null : drift.system(), drift == null ? null : drift.entitlement(),
                drift == null ? null : drift.member());
    }
}
