// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.util.Locale;

import arckit.identitymanager.domain.exception.InvalidAccountException;

/** Niveau d'administration d'un rôle : TIER0 est le plus sensible, TIER2 le moins. */
public enum Scope {
    TIER0, TIER1, TIER2;

    public static Scope parse(String value) {
        if (value == null || value.isBlank()) {
            throw new InvalidAccountException("The role scope is required (TIER0, TIER1 or TIER2)");
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidAccountException("Unknown role scope: " + value + " (expected TIER0, TIER1 or TIER2)");
        }
    }
}
