// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.util.List;

/** Corps de création ou de modification d'un rôle ; le nom n'est lu qu'à la création. */
public record RoleRequest(String name, String description, String scope,
        List<RoleDto.EntitlementDto> entitlements, String accountType, RoleDto.LifecycleDto lifecycle) {
}
