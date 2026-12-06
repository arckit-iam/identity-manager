// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.ValidationLevel;

/**
 * Demandes de droit : un rôle (ou une activité) demandé pour une personne, qui franchit les niveaux de validation du
 * rôle avant de devenir une assignation. Une demande peut régulariser un écart de l'annuaire.
 *
 * <p>Qui peut quoi : un gestionnaire ou un administrateur demande pour n'importe quelle personne, un responsable
 * d'équipe pour les membres de ses équipes, chacun pour lui-même (sa demande passe alors d'abord par son
 * responsable). Le niveau {@code TEAM_MANAGER} est validé par un responsable de la
 * personne (ou, à défaut, par un gestionnaire), {@code PUBLISHER} par un gestionnaire, {@code ADMIN} par un
 * administrateur. Seul un administrateur valide sa propre demande.
 */
public interface RequestManager {

    /**
     * Droit que l'on peut demander, présenté sans ses groupes : le catalogue est ouvert à tout appelant authentifié.
     *
     * @param kind {@code ROLE} ou {@code ACTIVITY}
     * @param accountType type de compte que délivre le rôle ; {@code null} : à choisir parmi {@code accountTypes}
     */
    record Requestable(String kind, String name, String description, String scope, String accountType,
            List<String> accountTypes, List<ValidationLevel> validationLevels) {
    }

    /** Catalogue des rôles et activités que l'on peut demander. */
    List<Requestable> requestables();

    /**
     * @param contractId contrat porteur ; {@code null} : l'unique contrat de la personne, ou le seul en cours
     * @param activity activité demandée, exclusif avec {@code role}
     * @param role rôle demandé, exclusif avec {@code activity}
     * @param accountType type de compte qui reçoit le rôle ; {@code null} : celui du rôle ou du compte écarté
     * @param driftSystem système de l'écart régularisé ({@code null} : demande sans écart)
     * @param driftEntitlement groupe de l'écart régularisé
     * @param driftMember membre de l'écart régularisé
     */
    record NewRequest(String employeeId, Long contractId, String activity, String role, String accountType,
            String reason, LocalDate startDate, LocalDate endDate, String driftSystem, String driftEntitlement,
            String driftMember) {
    }

    /** Qui est l'appelant pour ARC, et les personnes qu'il dirige. */
    CallerProfile profile(Caller caller);

    /**
     * Contrats d'une personne, pour choisir celui qui porte une demande : l'appelant la demande pour lui-même, pour
     * l'une des personnes qu'il dirige, ou est gestionnaire.
     */
    List<Contract> contractsFor(Caller caller, String employeeId);

    /** Demandes que l'appelant peut voir : toutes pour un gestionnaire, sinon les siennes et celles de ses personnes. */
    List<RightRequest> getRequests(Caller caller, RequestStatus status);

    RightRequest getRequest(Caller caller, Long id);

    RightRequest create(Caller caller, NewRequest request);

    /** Valide le niveau en attente ; au dernier niveau (ou sans niveau) l'assignation est créée. */
    RightRequest approve(Caller caller, Long id, String comment);

    /** Refuse la demande au niveau en attente ; le commentaire est obligatoire. */
    RightRequest reject(Caller caller, Long id, String comment);

    /** Retire une demande en attente (son auteur ou un administrateur). */
    RightRequest cancel(Caller caller, Long id);

    /** Demande en attente qui régularise cet écart. */
    Optional<RightRequest> findPendingForDrift(String system, String entitlement, String member);
}
