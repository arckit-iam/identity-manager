// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import arckit.identitymanager.domain.port.DirectoryCatalog;

/** Annuaires cibles configurés (lecture seule : ils sont définis par le déploiement, avec leurs agents). */
@RestController
public class RestDirectoryController {

    private final DirectoryCatalog catalog;

    @Autowired
    public RestDirectoryController(DirectoryCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/directories")
    public List<DirectoryDto> getDirectories() {
        String primary = catalog.defaultDirectory().id();
        return catalog.findAll().stream()
                .map(d -> new DirectoryDto(d.id(), d.label(), d.type().name(), d.id().equals(primary)))
                .toList();
    }
}
