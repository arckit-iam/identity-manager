// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.util.function.Supplier;
import java.util.regex.Pattern;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Entreprise courante. Elle provient du claim {@code company} du jeton de l'appelant ; hors requête
 * (consommateur Kafka, traitements planifiés), {@link #runAs} la fixe pour la durée du traitement.
 * Sans claim, l'entreprise est {@value #DEFAULT} : un déploiement mono-entreprise ne change pas.
 *
 * <p>Un claim présent mais mal formé est refusé et ne retombe jamais sur {@value #DEFAULT} :
 * ce serait mélanger les données de deux entreprises.
 */
public final class CompanyContext {

    public static final String DEFAULT = "default";

    private static final Pattern VALID = Pattern.compile("[a-z0-9][a-z0-9-]{1,39}");
    private static final ThreadLocal<String> EXPLICIT = new ThreadLocal<>();

    private CompanyContext() {
    }

    public static boolean isValid(String company) {
        return company != null && VALID.matcher(company).matches();
    }

    /** Entreprise des traitements en cours : celle fixée par {@link #runAs}, sinon celle du jeton, sinon {@value #DEFAULT}. */
    public static String current() {
        String explicit = EXPLICIT.get();
        if (explicit != null) {
            return explicit;
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            String claim = jwt.getClaimAsString("company");
            if (claim != null) {
                return require(claim);
            }
        }
        return DEFAULT;
    }

    /** Exécute le traitement pour l'entreprise donnée ({@value #DEFAULT} si elle est absente). */
    public static <T> T callAs(String company, Supplier<T> action) {
        String previous = EXPLICIT.get();
        EXPLICIT.set(company == null || company.isBlank() ? DEFAULT : require(company));
        try {
            return action.get();
        } finally {
            if (previous == null) {
                EXPLICIT.remove();
            } else {
                EXPLICIT.set(previous);
            }
        }
    }

    public static void runAs(String company, Runnable action) {
        callAs(company, () -> {
            action.run();
            return null;
        });
    }

    private static String require(String company) {
        if (!isValid(company)) {
            throw new IllegalArgumentException("Identifiant d'entreprise invalide");
        }
        return company;
    }
}
