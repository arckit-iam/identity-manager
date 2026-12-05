// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import arckit.identitymanager.domain.port.CompanyFeatures;

/**
 * Fonctions lues auprès du registre {@code arc-companies} ({@code GET /companies/me}) avec le jeton de
 * l'appelant, donc pour sa seule entreprise. Le résultat est gardé en cache un court instant : une fonction
 * retirée cesse d'être servie au plus tard à l'expiration du cache.
 *
 * <p>Registre injoignable : la dernière valeur connue est utilisée ; sans valeur, l'accès est refusé
 * (fermeture par défaut) plutôt qu'ouvert.
 */
public class RegistryCompanyFeatures implements CompanyFeatures {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CompanyView(String id, List<String> features) {
    }

    private record Cached(Set<String> features, Instant expiresAt) {
    }

    private static final Duration RETRY_DELAY = Duration.ofSeconds(10);

    private final RestClient client;
    private final Duration ttl;
    private final Clock clock;
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public RegistryCompanyFeatures(RestClient client, Duration ttl, Clock clock) {
        this.client = client;
        this.ttl = ttl;
        this.clock = clock;
    }

    @Override
    public boolean isEnabled(String company, String feature) {
        return featuresOf(company).contains(feature);
    }

    private Set<String> featuresOf(String company) {
        Cached cached = cache.get(company);
        Instant now = clock.instant();
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.features();
        }
        try {
            Set<String> features = fetch(company);
            cache.put(company, new Cached(features, now.plus(ttl)));
            return features;
        } catch (HttpClientErrorException.NotFound e) {
            // Entreprise inconnue du registre : aucune fonction.
            cache.put(company, new Cached(Set.of(), now.plus(ttl)));
            return Set.of();
        } catch (RestClientException | IllegalStateException e) {
            if (cached != null) {
                // Valeur périmée gardée, nouvelle tentative après un court délai pour ne pas harceler le registre.
                Duration retry = ttl.compareTo(RETRY_DELAY) < 0 ? ttl : RETRY_DELAY;
                cache.put(company, new Cached(cached.features(), now.plus(retry)));
                return cached.features();
            }
            throw new CompanyFeaturesUnavailableException("Registre des entreprises indisponible", e);
        }
    }

    private Set<String> fetch(String company) {
        String token = bearerToken();
        if (token == null) {
            throw new IllegalStateException("Aucun jeton de l'appelant pour interroger le registre");
        }
        CompanyView view = client.get().uri("/companies/me").headers(h -> h.setBearerAuth(token)).retrieve()
                .body(CompanyView.class);
        if (view == null || !company.equals(view.id())) {
            throw new IllegalStateException("Réponse du registre inattendue");
        }
        return view.features() == null ? Set.of() : Set.copyOf(view.features());
    }

    private static String bearerToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getPrincipal() instanceof Jwt jwt ? jwt.getTokenValue() : null;
    }
}
