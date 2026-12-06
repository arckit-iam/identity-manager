// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import arckit.personmanager.domain.model.Caller;

/** Appelant authentifié tel que le voit le domaine : identifiant de connexion et rôles ARC. */
final class Callers {

    private static final String PREFIX = "ROLE_";

    private Callers() {
    }

    static Caller of(Authentication authentication) {
        Set<String> roles = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith(PREFIX)).map(a -> a.substring(PREFIX.length()))
                .collect(Collectors.toSet());
        return new Caller(authentication.getName(), roles);
    }
}
