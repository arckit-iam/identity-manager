// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.util.List;

import arckit.identitymanager.domain.model.Team;

/**
 * Gestion des équipes et de leurs appartenances. Les équipes ne portent aucun droit : elles servent à délimiter ce que
 * voit un responsable d'équipe et à rattacher une personne à une organisation.
 */
public interface TeamManager {

    List<Team> getTeams();

    Team getTeam(String name);

    /** Équipes dont l'identité est membre ou responsable. */
    List<Team> getTeamsOf(String employeeId);

    /**
     * @param name identifiant de l'équipe (minuscules, chiffres, {@code . _ -})
     * @param parent équipe parente existante, ou {@code null}
     */
    Team createTeam(String name, String description, String parent);

    /** Remplace la description et le parent ; le nom ne change pas, et l'équipe ne peut pas devenir son propre ancêtre. */
    Team updateTeam(String name, String description, String parent);

    /** Refuse la suppression d'une équipe qui a des sous-équipes ; ses appartenances disparaissent avec elle. */
    void deleteTeam(String name);

    /** Ajoute le membre ; sans effet s'il l'est déjà. */
    Team addMember(String name, String employeeId);

    Team removeMember(String name, String employeeId);

    /** Ajoute le responsable ; sans effet s'il l'est déjà. */
    Team addManager(String name, String employeeId);

    Team removeManager(String name, String employeeId);
}
