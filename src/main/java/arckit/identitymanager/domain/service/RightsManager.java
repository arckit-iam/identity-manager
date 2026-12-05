// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.time.LocalDate;
import java.util.List;

import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.model.EffectiveRight;

/**
 * Droits d'une identité : des assignations portées par ses contrats, dont on déduit les droits effectifs sur la frise
 * des dates. Les droits d'une date donnée sont l'union de ceux des contrats actifs ; un droit commun à deux contrats
 * qui se chevauchent ou se suivent n'est ni dupliqué, ni retiré puis recréé : seule la différence est émise.
 */
public interface RightsManager {

    List<Assignment> getAssignments(String employeeId);

    /** Droits effectifs calculés, avec leur compte et leurs dates. */
    List<EffectiveRight> getRights(String employeeId);

    /**
     * Assigne une activité à un contrat de l'identité. Chaque ligne de l'activité devient un droit sur le compte du type
     * demandé, créé automatiquement s'il manque.
     *
     * @param startDate resserre le début (facultatif) ; jamais avant le début du contrat
     * @param endDate resserre la fin (facultatif) ; jamais après la fin du contrat
     */
    Assignment assignActivity(String employeeId, Long contractId, String activityName, LocalDate startDate,
            LocalDate endDate);

    /** Assigne directement un rôle sur un type de compte (exception) ; le motif est obligatoire. */
    Assignment assignRole(String employeeId, Long contractId, String roleName, String accountType, String reason,
            LocalDate startDate, LocalDate endDate);

    /** Change les dates d'une assignation ; les ordres en attente sont annulés puis replanifiés. */
    Assignment updateAssignmentDates(String employeeId, Long assignmentId, LocalDate startDate, LocalDate endDate);

    /** Retire l'assignation : les droits qu'aucune autre ne justifie sont retirés. */
    void removeAssignment(String employeeId, Long assignmentId);

    /** Recalcule les droits de l'identité à partir de ses contrats et assignations, et n'émet que la différence. */
    void reconcile(String employeeId);

    /** Retire toutes les assignations de l'identité puis ses droits (l'identité va être supprimée). */
    void releaseAll(String employeeId);
}
