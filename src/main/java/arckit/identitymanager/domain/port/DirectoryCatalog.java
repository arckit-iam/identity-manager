// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.Directory;

/** Catalogue des annuaires cibles (défini par la configuration du déploiement). */
public interface DirectoryCatalog {

    /** Tous les annuaires, le défaut en premier. */
    List<Directory> findAll();

    /** Annuaire qui reçoit les comptes dont le type ne désigne aucun annuaire. */
    Directory defaultDirectory();

    default Optional<Directory> findById(String id) {
        return findAll().stream().filter(d -> d.id().equals(id)).findFirst();
    }
}
