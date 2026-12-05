// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.OffsetDateTime;

public record IdentityDto(
        String employeeId,
        String firstName,
        String lastName,
        String email,
        OffsetDateTime createdAt) {
}
