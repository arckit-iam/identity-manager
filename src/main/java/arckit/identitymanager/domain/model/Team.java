// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * Équipe ou organisation : un regroupement d'identités, éventuellement hiérarchique (service, direction, entité).
 * Le nom est l'identifiant de l'équipe et ne change pas. L'appartenance est une donnée du référentiel : elle ne
 * produit aucun ordre vers un annuaire. Une identité peut appartenir à plusieurs équipes.
 */
@Data
public class Team {
    Long id;
    String name;
    String description;
    /** Nom de l'équipe parente ; {@code null} pour une équipe de premier niveau. */
    String parent;
    /** Matricules des responsables (il n'est pas nécessaire d'être membre pour diriger une équipe). */
    List<String> managers = new ArrayList<>();
    /** Matricules des membres. */
    List<String> members = new ArrayList<>();
    OffsetDateTime createdAt;
}
