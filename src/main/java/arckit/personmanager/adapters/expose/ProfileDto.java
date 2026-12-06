// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.List;

import arckit.personmanager.domain.model.CallerProfile;

/**
 * L'appelant pour ARC. {@code employeeId} est absent si son identifiant de connexion n'est pas celui d'un compte
 * corrélé ; {@code managedTeams} et {@code managedPeople} sont les équipes qu'il dirige et leurs membres.
 */
public record ProfileDto(String username, String employeeId, List<String> managedTeams, List<String> managedPeople) {

    static ProfileDto of(CallerProfile p) {
        return new ProfileDto(p.username(), p.employeeId(), p.managedTeams(), p.managedPeople());
    }
}
