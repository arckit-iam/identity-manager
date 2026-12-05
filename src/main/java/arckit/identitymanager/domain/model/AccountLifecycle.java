// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import arckit.identitymanager.domain.exception.InvalidAccountException;

/**
 * Règle de cycle de vie du compte qu'un rôle délivre, en nombre de jours autour des dates de droit (début D, dernier
 * jour F). Une valeur absente prend son défaut :
 * <ul>
 * <li>{@code createLeadDays} (x, défaut 0) : le compte est créé x jours avant D, et les droits lui sont donnés dès lors ;</li>
 * <li>{@code enableLeadDays} (y, défaut x, au plus x) : le compte est activé y jours avant D ; entre sa création et son
 * activation il existe avec ses droits mais reste désactivé ;</li>
 * <li>{@code deleteDelayDays} (b, défaut 0) : le compte est supprimé b jours après la fin des droits ;</li>
 * <li>{@code disableDelayDays} (a, défaut b, au plus b) : le compte est désactivé a jours après la fin des droits ; entre
 * sa désactivation et sa suppression il est conservé (période de grâce).</li>
 * </ul>
 */
public record AccountLifecycle(Integer createLeadDays, Integer enableLeadDays, Integer disableDelayDays,
        Integer deleteDelayDays) {

    public static final int MAX_DAYS = 3650;

    /** Aucune règle : compte créé et activé au début du droit, désactivé et supprimé à sa fin. */
    public static final AccountLifecycle DEFAULT = new AccountLifecycle(null, null, null, null);

    public AccountLifecycle {
        check("createLeadDays", createLeadDays);
        check("enableLeadDays", enableLeadDays);
        check("disableDelayDays", disableDelayDays);
        check("deleteDelayDays", deleteDelayDays);
        int create = createLeadDays == null ? 0 : createLeadDays;
        if (enableLeadDays != null && enableLeadDays > create) {
            throw new InvalidAccountException("enableLeadDays (" + enableLeadDays
                    + ") cannot exceed createLeadDays (" + create + "): an account cannot be enabled before it exists");
        }
        int delete = deleteDelayDays == null ? 0 : deleteDelayDays;
        if (disableDelayDays != null && disableDelayDays > delete) {
            throw new InvalidAccountException("disableDelayDays (" + disableDelayDays
                    + ") cannot exceed deleteDelayDays (" + delete + "): an account cannot be disabled after its deletion");
        }
    }

    /** x : jours de création avant le début du droit. */
    public int create() {
        return createLeadDays == null ? 0 : createLeadDays;
    }

    /** y : jours d'activation avant le début du droit. */
    public int enable() {
        return enableLeadDays == null ? create() : enableLeadDays;
    }

    /** b : jours de suppression après la fin du droit. */
    public int delete() {
        return deleteDelayDays == null ? 0 : deleteDelayDays;
    }

    /** a : jours de désactivation après la fin du droit. */
    public int disable() {
        return disableDelayDays == null ? delete() : disableDelayDays;
    }

    private static void check(String field, Integer value) {
        if (value != null && (value < 0 || value > MAX_DAYS)) {
            throw new InvalidAccountException(field + " must be between 0 and " + MAX_DAYS + " days");
        }
    }
}