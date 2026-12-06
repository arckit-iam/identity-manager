// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

/** Écart d'appartenance à traiter ({@code system}, {@code entitlement}, {@code member} comme dans {@code GET /drifts}) ; {@code reason} : motif d'une exception. */
public record DriftActionRequest(String system, String entitlement, String member, String reason) {
}
