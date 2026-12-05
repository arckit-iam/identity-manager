// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.util.List;

import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;

/** Gestion des activités : fonctions métier qui regroupent des rôles, chacun sur un type de compte. */
public interface ActivityManager {

    List<Activity> getActivities();

    Activity getActivity(String name);

    /**
     * @param name identifiant de l'activité (minuscules, chiffres, {@code . _ -})
     * @param lines au moins une ligne, sans doublon ; le rôle doit exister, le type de compte être un type utilisateur
     *              et compatible avec le niveau du rôle
     */
    Activity createActivity(String name, String description, List<ActivityLine> lines);

    /**
     * Remplace la description et les lignes ; le nom ne change pas. Les droits des identités qui portent l'activité sont
     * recalculés : seule la différence est émise.
     */
    Activity updateActivity(String name, String description, List<ActivityLine> lines);

    /** Refusée tant qu'une assignation porte l'activité. */
    void deleteActivity(String name);
}
