// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.util.List;

import arckit.identitymanager.domain.model.Drift;

/**
 * Écarts entre l'annuaire et ARC : ce que les agents ont observé en dehors des ordres d'ARC (origine {@code external}
 * ou inconnue) et que les rôles et droits effectifs ne justifient pas. Le rapprochement se fait sur le nom du groupe
 * (sans tenir compte de la casse) et sur l'identifiant du compte.
 */
public interface DriftManager {

    List<Drift> getDrifts();
}
