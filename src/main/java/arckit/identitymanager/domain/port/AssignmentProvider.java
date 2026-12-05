// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.Assignment;

/** Persistance des assignations. */
public interface AssignmentProvider {

    Assignment save(Assignment assignment);

    Optional<Assignment> findById(Long id);

    /** Assignations d'une identité, dans l'ordre de création. */
    List<Assignment> findByEmployee(String employeeId);

    /** Assignations d'une activité, toutes identités confondues. */
    List<Assignment> findByActivity(String activityName);

    boolean existsByActivity(String activityName);

    /** Vrai si au moins une assignation directe porte ce rôle. */
    boolean existsByRole(String roleName);

    void deleteById(Long id);
}
