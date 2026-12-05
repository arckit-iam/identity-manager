// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.LocalDate;

/**
 * Nouveau calendrier d'un compte ; une date absente signifie « sans date ». {@code enableDate} est le premier jour actif,
 * {@code disableDate} le dernier jour actif, {@code endDate} le dernier jour d'existence.
 */
public record DatesRequest(LocalDate startDate, LocalDate enableDate, LocalDate disableDate, LocalDate endDate) {

    public DatesRequest(LocalDate startDate, LocalDate endDate) {
        this(startDate, null, null, endDate);
    }
}
