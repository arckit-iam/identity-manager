// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.LocalDate;
import java.time.OffsetDateTime;

public record AssignmentDto(Long id, String employeeId, Long contractId, String source, String activity, String role,
        String accountType, String reason, LocalDate startDate, LocalDate endDate, OffsetDateTime createdAt) {
}
