// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;

import org.hibernate.cfg.AvailableSettings;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import arckit.identitymanager.domain.port.CompanyFeatures;

/**
 * Isolation par entreprise (document 18 d'arc-docs) : discriminant Hibernate {@code @TenantId} alimenté par le
 * claim {@code company}, et {@code FeatureGate} devant les contrôleurs.
 *
 * <ul>
 *   <li>{@code arc.companies.registry-url} vide (défaut) : toutes les fonctions sont actives, sauf
 *       {@code arc.features.disabled} ;</li>
 *   <li>renseigné : les fonctions viennent du registre {@code arc-companies}, avec un cache de
 *       {@code arc.companies.cache-ttl}.</li>
 * </ul>
 */
@Configuration
public class TenancyConfig implements WebMvcConfigurer {

    private final CompanyFeatures features;

    public TenancyConfig(CompanyFeatures features) {
        this.features = features;
    }

    @Bean
    static HibernatePropertiesCustomizer companyTenantResolver() {
        return properties -> properties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER,
                new CompanyIdentifierResolver());
    }

    @Bean
    @ConditionalOnExpression("'${arc.companies.registry-url:}'.isEmpty()")
    static CompanyFeatures configuredCompanyFeatures(@Value("${arc.features.disabled:}") List<String> disabled) {
        return new ConfiguredCompanyFeatures(Set.copyOf(disabled.stream().map(String::trim)
                .filter(s -> !s.isEmpty()).toList()));
    }

    @Bean
    @ConditionalOnExpression("!'${arc.companies.registry-url:}'.isEmpty()")
    static CompanyFeatures registryCompanyFeatures(@Value("${arc.companies.registry-url}") String url,
            @Value("${arc.companies.cache-ttl:PT1M}") Duration ttl) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        return new RegistryCompanyFeatures(RestClient.builder().baseUrl(url).requestFactory(factory).build(), ttl,
                Clock.systemUTC());
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new FeatureGateInterceptor(features));
    }
}
