// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.LocalDate;

/**
 * Assignation sur un contrat : soit une {@code activity}, soit (exception) un {@code role} avec son
 * {@code accountType} et un {@code reason} obligatoire. Les dates, facultatives, resserrent celles du contrat.
 */
public record AssignmentRequest(Long contractId, String activity, String role, String accountType, String reason,
        LocalDate startDate, LocalDate endDate) {
}
