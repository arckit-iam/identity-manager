// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import arckit.identitymanager.adapters.tenancy.RequiresFeature;
import arckit.identitymanager.domain.service.DriftManager;

/** Groupes observés dans l'annuaire et traitement des groupes créés hors ARC (orphelins). */
@RequiresFeature("roles-activities")
@RestController
public class RestEntitlementController {

    private final DriftManager driftManager;

    @Autowired
    public RestEntitlementController(DriftManager driftManager) {
        this.driftManager = driftManager;
    }

    /** Groupes connus par {@code arc.sync.entitlement}, hors groupes supprimés ; vide tant que la découverte est désactivée. */
    @GetMapping("/entitlements")
    public List<EntitlementDto> getEntitlements() {
        return driftManager.getEntitlements().stream().map(EntitlementDto::of).toList();
    }

    /**
     * Traite un groupe orphelin : rattaché à un produit ou transverse. Le rattachement effectif (profil du produit)
     * est fait dans {@code product-manager} ; ici on retient la décision pour que le groupe ne soit plus un écart.
     */
    @PutMapping("/entitlements/treatment")
    public EntitlementDto treat(@RequestBody TreatmentRequest request) {
        return EntitlementDto.of(
                driftManager.treat(request.system(), request.name(), request.treatment(), request.product()));
    }

    /** Annule le traitement : le groupe redevient un écart s'il est toujours hors ARC et sans rôle. */
    @DeleteMapping("/entitlements/treatment")
    public EntitlementDto untreat(@RequestParam String system, @RequestParam String name) {
        return EntitlementDto.of(driftManager.untreat(system, name));
    }
}
