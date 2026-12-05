// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.OffsetDateTime;
import java.util.List;

public record ActivityDto(String name, String description, List<LineDto> lines, OffsetDateTime createdAt) {

    public record LineDto(String role, String accountType) {
    }
}
