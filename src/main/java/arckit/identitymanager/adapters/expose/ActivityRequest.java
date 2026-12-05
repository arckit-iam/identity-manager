// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.util.List;

/** Corps de création ou de modification d'une activité ; le nom n'est lu qu'à la création. */
public record ActivityRequest(String name, String description, List<ActivityDto.LineDto> lines) {
}
