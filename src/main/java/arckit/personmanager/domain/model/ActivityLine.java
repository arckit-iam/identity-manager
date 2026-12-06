// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

/** Ligne d'activité : un rôle, délivré sur un type de compte donné. */
public record ActivityLine(String role, String accountType) {
}
