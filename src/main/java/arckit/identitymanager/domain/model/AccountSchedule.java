// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.LocalDate;

/**
 * Calendrier d'un compte. Une date absente signifie « pas d'étape » :
 * <ul>
 * <li>{@code startDate} : premier jour d'existence, la création est exécutée à son début (immédiate si absente) ;</li>
 * <li>{@code enableDate} : premier jour d'activité, après la création (le compte est alors créé désactivé) ;</li>
 * <li>{@code disableDate} : dernier jour d'activité (inclus) ; le compte est ensuite désactivé et conservé ;</li>
 * <li>{@code endDate} : dernier jour d'existence (inclus) ; la suppression est exécutée au début du jour suivant.</li>
 * </ul>
 */
public record AccountSchedule(LocalDate startDate, LocalDate enableDate, LocalDate disableDate, LocalDate endDate) {

    /** Compte créé et actif tout de suite, supprimé après {@code endDate}. */
    public static AccountSchedule of(LocalDate startDate, LocalDate endDate) {
        return new AccountSchedule(startDate, null, null, endDate);
    }

    /**
     * Ramène le calendrier à sa forme utile : une activation qui n'est pas postérieure à la création (ou à aujourd'hui)
     * n'est pas une étape, pas plus qu'une désactivation le dernier jour d'existence.
     */
    public AccountSchedule normalized(LocalDate today) {
        LocalDate created = startDate != null && startDate.isAfter(today) ? startDate : today;
        LocalDate enable = enableDate != null && enableDate.isAfter(created) ? enableDate : null;
        LocalDate disable = disableDate != null && !disableDate.equals(endDate) ? disableDate : null;
        return new AccountSchedule(startDate, enable, disable, endDate);
    }
}
