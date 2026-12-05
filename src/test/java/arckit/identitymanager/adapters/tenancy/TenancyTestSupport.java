// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.time.Instant;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Outils de test : simule un appelant authentifié, avec ou sans claim {@code company}. */
final class TenancyTestSupport {

    private TenancyTestSupport() {
    }

    static void authenticate(String company, String tokenValue) {
        Jwt.Builder builder = Jwt.withTokenValue(tokenValue).header("alg", "RS256").subject("alice")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300));
        if (company != null) {
            builder.claim("company", company);
        }
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(builder.build()));
    }

    static void clear() {
        SecurityContextHolder.clearContext();
    }
}
