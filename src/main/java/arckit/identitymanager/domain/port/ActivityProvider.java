// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.Activity;

/** Persistance des activités. */
public interface ActivityProvider {

    Activity save(Activity activity);

    Optional<Activity> findByName(String name);

    boolean existsByName(String name);

    /** Toutes les activités, triées par nom. */
    List<Activity> findAll();

    /** Vrai si au moins une activité contient une ligne sur ce rôle. */
    boolean existsByRole(String roleName);

    void deleteByName(String name);
}
