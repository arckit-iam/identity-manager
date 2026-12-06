// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.util.List;

/**
 * Qui est l'appelant pour ARC : son matricule si son identifiant de connexion est celui d'un compte corrélé, et les
 * équipes qu'il dirige (avec leurs membres, ses « personnes »).
 */
public record CallerProfile(String username, String employeeId, List<String> managedTeams,
        List<String> managedPeople) {
}
