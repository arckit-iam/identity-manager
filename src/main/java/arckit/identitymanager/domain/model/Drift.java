// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Écart entre l'annuaire et ce qu'ARC justifie.
 *
 * @param kind nature de l'écart
 * @param system système de l'annuaire qui a émis l'événement
 * @param entitlement nom du groupe concerné
 * @param member membre concerné ({@code null} pour un écart sur le groupe lui-même)
 * @param account compte ARC rapproché du membre ({@code null} : aucun)
 * @param employeeId matricule de l'identité du compte ({@code null} : aucun)
 * @param roles rôles ARC qui référencent le groupe (vide : le groupe n'est dans aucun rôle)
 * @param origin origine de l'événement ({@code external}, ou {@code null} lorsque l'agent ne la renseigne pas)
 * @param detectedAt date de l'événement qui a créé l'écart
 */
public record Drift(DriftKind kind, String system, String entitlement, String member, String account,
        String employeeId, List<String> roles, String origin, OffsetDateTime detectedAt) {
}
