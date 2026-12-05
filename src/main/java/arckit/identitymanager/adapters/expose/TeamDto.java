// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.OffsetDateTime;
import java.util.List;

/** Équipe ; {@code managers} et {@code members} sont des matricules. */
public record TeamDto(String name, String description, String parent, List<String> managers, List<String> members,
        OffsetDateTime createdAt) {
}
