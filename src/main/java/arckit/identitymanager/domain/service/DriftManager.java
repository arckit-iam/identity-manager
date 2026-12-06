// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.util.List;

import arckit.identitymanager.domain.model.Drift;
import arckit.identitymanager.domain.model.EntitlementTreatment;
import arckit.identitymanager.domain.model.ObservedEntitlement;

/**
 * Écarts entre l'annuaire et ARC : ce que les agents ont observé en dehors des ordres d'ARC (origine {@code external}
 * ou inconnue) et que les rôles et droits effectifs ne justifient pas. Le rapprochement se fait sur le nom du groupe
 * (sans tenir compte de la casse) et sur l'identifiant du compte.
 *
 * <p>Un groupe créé hors ARC (« orphelin ») cesse d'être un écart quand un rôle le référence ou quand il est
 * <em>traité</em> : rattaché à un produit ou déclaré transverse.
 */
public interface DriftManager {

    List<Drift> getDrifts();

    /** Groupes observés dans l'annuaire, avec leur traitement ; les groupes supprimés en sont exclus. */
    List<ObservedEntitlement> getEntitlements();

    /**
     * Enregistre le traitement d'un groupe observé. {@code product} est obligatoire pour {@code PRODUCT} et ignoré pour
     * {@code TRANSVERSAL}.
     */
    ObservedEntitlement treat(String system, String name, EntitlementTreatment treatment, String product);

    /** Annule le traitement d'un groupe : il redevient un écart s'il est toujours hors ARC et sans rôle. */
    ObservedEntitlement untreat(String system, String name);
}
