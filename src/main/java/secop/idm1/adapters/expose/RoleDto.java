// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.adapters.expose;

import java.time.OffsetDateTime;
import java.util.List;

public record RoleDto(String name, String description, String scope, List<EntitlementDto> entitlements,
        OffsetDateTime createdAt) {

    public record EntitlementDto(String system, String name) {
    }
}
