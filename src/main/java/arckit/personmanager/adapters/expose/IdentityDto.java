// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.OffsetDateTime;

public record IdentityDto(
        String employeeId,
        String firstName,
        String lastName,
        String email,
        String temporaryEmail,
        OffsetDateTime createdAt) {
}
