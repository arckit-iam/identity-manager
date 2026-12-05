// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import arckit.identitymanager.domain.port.CompanyFeatures;

class CompanyFeaturesTest {

    private static final String JSON = "{\"id\":\"acme\",\"name\":\"Acme\",\"features\":[\"products\",\"identities\"]}";

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T10:00:00Z"));
    private final Clock clock = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    };

    private MockRestServiceServer server;
    private RegistryCompanyFeatures registry;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://registry.test");
        server = MockRestServiceServer.bindTo(builder).build();
        registry = new RegistryCompanyFeatures(builder.build(), Duration.ofMinutes(1), clock);
        TenancyTestSupport.authenticate("acme", "caller-token");
    }

    @AfterEach
    void tearDown() {
        TenancyTestSupport.clear();
    }

    @Test
    void configuredFeaturesAreAllEnabledExceptTheDisabledOnes() {
        CompanyFeatures features = new ConfiguredCompanyFeatures(Set.of("teams"));

        assertTrue(features.isEnabled("acme", "identities"));
        assertFalse(features.isEnabled("acme", "teams"));
        assertFalse(features.isEnabled("globex", "teams"));
    }

    @Test
    void asksTheRegistryWithTheCallerTokenAndCachesTheAnswer() {
        server.expect(ExpectedCount.once(), requestTo("http://registry.test/companies/me"))
                .andExpect(header("Authorization", "Bearer caller-token"))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));

        assertTrue(registry.isEnabled("acme", "products"));
        assertFalse(registry.isEnabled("acme", "teams"));
        assertTrue(registry.isEnabled("acme", "identities"));

        server.verify();
    }

    @Test
    void refreshesAfterTheCacheExpires() {
        server.expect(ExpectedCount.twice(), requestTo("http://registry.test/companies/me"))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));

        assertTrue(registry.isEnabled("acme", "products"));
        now.set(now.get().plusSeconds(61));
        assertTrue(registry.isEnabled("acme", "products"));

        server.verify();
    }

    @Test
    void anUnknownCompanyHasNoFeature() {
        server.expect(requestTo("http://registry.test/companies/me")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertFalse(registry.isEnabled("acme", "products"));
        assertFalse(registry.isEnabled("acme", "identities"));
        server.verify();
    }

    @Test
    void failsClosedWhenTheRegistryIsDownWithoutCachedValue() {
        server.expect(requestTo("http://registry.test/companies/me")).andRespond(withServerError());

        assertThrows(CompanyFeaturesUnavailableException.class, () -> registry.isEnabled("acme", "products"));
    }

    @Test
    void keepsTheLastKnownFeaturesWhenTheRegistryGoesDown() {
        server.expect(requestTo("http://registry.test/companies/me"))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://registry.test/companies/me")).andRespond(withServerError());
        assertTrue(registry.isEnabled("acme", "products"));

        now.set(now.get().plusSeconds(120));

        assertTrue(registry.isEnabled("acme", "products"));
        assertFalse(registry.isEnabled("acme", "teams"));
    }

    @Test
    void refusesAnAnswerForAnotherCompany() {
        server.expect(requestTo("http://registry.test/companies/me"))
                .andRespond(withSuccess(JSON.replace("acme", "globex"), MediaType.APPLICATION_JSON));

        assertThrows(CompanyFeaturesUnavailableException.class, () -> registry.isEnabled("acme", "products"));
    }

    @Test
    void cannotAskTheRegistryWithoutACallerToken() {
        TenancyTestSupport.clear();

        assertThrows(CompanyFeaturesUnavailableException.class, () -> registry.isEnabled("acme", "products"));
    }

    @Test
    void treatsMissingFeaturesAsNone() {
        server.expect(requestTo("http://registry.test/companies/me"))
                .andRespond(withSuccess("{\"id\":\"acme\"}", MediaType.APPLICATION_JSON));

        assertFalse(registry.isEnabled("acme", "products"));
    }

    @Test
    void tenancyConfigRegistersTheGateInterceptor() {
        org.springframework.web.servlet.config.annotation.InterceptorRegistry registry =
                org.mockito.Mockito.mock(org.springframework.web.servlet.config.annotation.InterceptorRegistry.class);
        org.mockito.Mockito.when(registry.addInterceptor(org.mockito.ArgumentMatchers.any()))
                .thenReturn(org.mockito.Mockito.mock(
                        org.springframework.web.servlet.config.annotation.InterceptorRegistration.class));

        new TenancyConfig(new ConfiguredCompanyFeatures(Set.of())).addInterceptors(registry);

        org.mockito.Mockito.verify(registry).addInterceptor(org.mockito.ArgumentMatchers.any(FeatureGateInterceptor.class));
    }

    @Test
    void tenancyConfigPicksTheFeatureSourceAndRegistersTheResolver() {
        assertInstanceOf(ConfiguredCompanyFeatures.class,
                TenancyConfig.configuredCompanyFeatures(java.util.List.of(" teams ", "")));
        assertFalse(TenancyConfig.configuredCompanyFeatures(java.util.List.of(" teams ", ""))
                .isEnabled("acme", "teams"));
        assertInstanceOf(RegistryCompanyFeatures.class,
                TenancyConfig.registryCompanyFeatures("http://registry.test", Duration.ofMinutes(1)));

        Map<String, Object> properties = new HashMap<>();
        HibernatePropertiesCustomizer customizer = TenancyConfig.companyTenantResolver();
        customizer.customize(properties);
        assertEquals(1, properties.size());
        assertInstanceOf(CompanyIdentifierResolver.class, properties.values().iterator().next());
    }
}
