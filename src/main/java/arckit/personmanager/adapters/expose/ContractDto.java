// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;

public record ContractDto(Long id, String identity, String reference, String source, String type,
        LocalDate startDate, LocalDate endDate, Map<String, Object> metadata, OffsetDateTime createdAt) {
}