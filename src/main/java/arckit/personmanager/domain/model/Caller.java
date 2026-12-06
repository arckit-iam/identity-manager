// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.util.Set;

/**
 * Appelant authentifié : identifiant de connexion (claim {@code sub}) et rôles ARC (sans le préfixe {@code ROLE_}).
 * Le domaine ne dépend d'aucun mécanisme d'authentification.
 */
public record Caller(String username, Set<String> roles) {

    public static final String ADMIN = "ARC_ADMIN";
    public static final String PUBLISHER = "ARC_PUBLISHER";

    public boolean isAdmin() {
        return roles.contains(ADMIN);
    }

    /** Gestionnaire ou administrateur : il peut traiter n'importe quel écart et valider les niveaux qu'il couvre. */
    public boolean isPublisher() {
        return roles.contains(PUBLISHER) || isAdmin();
    }
}
