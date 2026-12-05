// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.Role;

/** Persistance des rôles. */
public interface RoleProvider {

    Role save(Role role);

    Optional<Role> findByName(String name);

    boolean existsByName(String name);

    /** Tous les rôles, triés par nom. */
    List<Role> findAll();

    void deleteByName(String name);
}
