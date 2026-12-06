// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Protège l'API par jeton JWT émis par arc-auth. Les rôles ARC proviennent du claim
 * {@code roles}. L'API est sans état : pas de session, donc pas de protection CSRF.
 *
 * <ul>
 *   <li>{@code GET} sur {@code /identities/**}, {@code /accounts/**} et {@code /account-types} :
 *       {@code ARC_READER}, {@code ARC_PUBLISHER} ou {@code ARC_ADMIN}</li>
 *   <li>{@code POST}, {@code PUT} et {@code DELETE} sur ces chemins : {@code ARC_PUBLISHER} ou {@code ARC_ADMIN}</li>
 *   <li>{@code GET} sur {@code /roles/**} et {@code /activities/**} : {@code ARC_READER}, {@code ARC_PUBLISHER} ou
 *       {@code ARC_ADMIN} ; {@code POST}, {@code PUT} et {@code DELETE} : {@code ARC_ADMIN} seul (un rôle peut porter
 *       des droits TIER0). Les assignations et droits d'une identité ({@code /identities/{id}/assignments},
 *       {@code /rights}) suivent les règles de {@code /identities/**}</li>
 *   <li>{@code GET} sur {@code /directories} (annuaires cibles) et {@code /teams/**} (équipes) : mêmes lecteurs ;
 *       {@code GET /drifts} (écarts entre l'annuaire et ARC) et {@code GET /entitlements} (groupes observés) : mêmes
 *       lecteurs ; {@code PUT} et {@code DELETE /entitlements/treatment} (traiter un groupe orphelin) :
 *       {@code ARC_PUBLISHER} ou {@code ARC_ADMIN} ;
 *       écritures sur {@code /teams/**} : {@code ARC_ADMIN} seul (l'appartenance délimite le périmètre d'un
 *       responsable d'équipe)</li>
 *   <li>{@code /actuator/health} : public (sondes)</li>
 *   <li>tout le reste : refusé</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = "ARC_ADMIN";
    private static final String PUBLISHER = "ARC_PUBLISHER";
    private static final String READER = "ARC_READER";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/identities", "/identities/**", "/accounts", "/accounts/**",
                                "/account-types", "/contracts", "/contract-types", "/roles", "/roles/**", "/activities",
                                "/activities/**", "/directories", "/teams", "/teams/**", "/drifts", "/entitlements")
                                .hasAnyRole(READER, PUBLISHER, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/entitlements/treatment").hasAnyRole(PUBLISHER, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/entitlements/treatment").hasAnyRole(PUBLISHER, ADMIN)
                        .requestMatchers(HttpMethod.POST, "/teams").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/teams/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/teams/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/roles").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/roles/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/roles/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/activities").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/activities/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/activities/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/identities", "/identities/**", "/accounts", "/accounts/**")
                                .hasAnyRole(PUBLISHER, ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/identities/**", "/accounts/**")
                                .hasAnyRole(PUBLISHER, ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/identities/**", "/accounts/**")
                                .hasAnyRole(PUBLISHER, ADMIN)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable);
        return http.build();
    }

    /** Transforme le claim {@code roles} en autorités {@code ROLE_ARC_*}. */
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
