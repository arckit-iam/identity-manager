// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

/** Décision d'un valideur : commentaire facultatif à la validation, obligatoire au refus. */
public record DecisionRequest(String comment) {
}
