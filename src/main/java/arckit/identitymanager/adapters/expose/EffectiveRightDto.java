// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Droit effectif : un rôle sur un compte pendant une période ({@code endDate} : dernier jour inclus, absent : sans fin). */
public record EffectiveRightDto(Long id, String employeeId, String role, String accountType, String account,
        LocalDate startDate, LocalDate endDate, OffsetDateTime createdAt) {
}
