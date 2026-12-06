// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import arckit.identitymanager.adapters.tenancy.RequiresFeature;
import arckit.identitymanager.domain.service.DriftManager;

@RequiresFeature("roles-activities")
@RestController
public class RestDriftController {

    private final DriftManager driftManager;

    @Autowired
    public RestDriftController(DriftManager driftManager) {
        this.driftManager = driftManager;
    }

    /** Écarts entre l'annuaire et ARC, du plus récent au plus ancien ; vide tant que la découverte est désactivée. */
    @GetMapping("/drifts")
    public List<DriftDto> getDrifts() {
        return driftManager.getDrifts().stream().map(DriftDto::of).toList();
    }
}
