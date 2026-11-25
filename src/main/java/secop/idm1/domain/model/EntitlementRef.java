// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.domain.model;

/** Référence à un droit (groupe d'annuaire) : le système cible et le nom du groupe. */
public record EntitlementRef(String system, String name) {
}
