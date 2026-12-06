// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import arckit.personmanager.domain.exception.InvalidAccountException;

/**
 * Niveau de validation d'une demande de droit, par ordre de responsabilité croissante. Un rôle déclare les niveaux
 * (facultatifs) que ses demandes doivent franchir ; une activité demande l'union de ceux de ses rôles.
 */
public enum ValidationLevel {
    /** Un responsable de l'équipe de la personne concernée. */
    TEAM_MANAGER,
    /** Un gestionnaire ({@code ARC_PUBLISHER}). */
    PUBLISHER,
    /** Un administrateur ({@code ARC_ADMIN}). */
    ADMIN;

    public static ValidationLevel parse(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidAccountException("A validation level is required");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidAccountException(
                    "Unknown validation level: " + value + " (TEAM_MANAGER, PUBLISHER or ADMIN)");
        }
    }

    /** Union de plusieurs listes de niveaux, sans doublon, dans l'ordre de responsabilité croissante. */
    public static List<ValidationLevel> union(Collection<List<ValidationLevel>> lists) {
        TreeSet<ValidationLevel> merged = new TreeSet<>();
        lists.forEach(merged::addAll);
        return List.copyOf(merged);
    }
}
