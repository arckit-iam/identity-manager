// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.domain.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * Rôle : ensemble cohérent de droits (groupes d'annuaire), éventuellement de plusieurs produits.
 * Le nom est l'identifiant du rôle et ne change pas ; le niveau (scope) est déclaré à la création.
 */
@Data
public class Role {
    Long id;
    String name;
    String description;
    Scope scope;
    List<EntitlementRef> entitlements = new ArrayList<>();
    OffsetDateTime createdAt;
}
