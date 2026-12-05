// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.Team;

/** Persistance des équipes. */
public interface TeamProvider {

    Team save(Team team);

    Optional<Team> findByName(String name);

    boolean existsByName(String name);

    /** Toutes les équipes, triées par nom. */
    List<Team> findAll();

    /** Les équipes dont l'identité est membre ou responsable, triées par nom. */
    List<Team> findByPerson(String employeeId);

    /** Indique si au moins une équipe a celle-ci pour parent. */
    boolean hasChildren(String name);

    void deleteByName(String name);
}
