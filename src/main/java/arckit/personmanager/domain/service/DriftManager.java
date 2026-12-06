// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.service;

import java.util.List;

import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.model.EntitlementTreatment;
import arckit.personmanager.domain.model.ObservedEntitlement;
import arckit.personmanager.domain.model.ObservedMembership;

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

    /** Appartenances dont l'écart a été accepté en exception (avec leur motif) : elles ne sont plus signalées. */
    List<ObservedMembership> getExceptions();

    /**
     * Retire du groupe le membre d'une appartenance non justifiée : un ordre de retrait est émis pour son compte.
     * Un gestionnaire ou un administrateur le peut pour tout écart, un responsable d'équipe pour les membres de ses
     * équipes. Le membre doit être un compte connu d'ARC.
     */
    void removeMembership(Caller caller, String system, String entitlement, String member);

    /** Accepte l'écart en exception (motif obligatoire) ; réservé aux gestionnaires et administrateurs. */
    ObservedMembership acceptException(Caller caller, String system, String entitlement, String member,
            String reason);

    /** Lève une exception : l'écart est de nouveau signalé s'il subsiste. Gestionnaires et administrateurs. */
    ObservedMembership revokeException(Caller caller, String system, String entitlement, String member);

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
