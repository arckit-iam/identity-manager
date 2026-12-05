// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CompanyContextTest {

    @AfterEach
    void tearDown() {
        TenancyTestSupport.clear();
    }

    @Test
    void defaultsWithoutTokenOrClaim() {
        assertEquals("default", CompanyContext.current());

        TenancyTestSupport.authenticate(null, "t");
        assertEquals("default", CompanyContext.current());
    }

    @Test
    void readsTheClaimOfTheCaller() {
        TenancyTestSupport.authenticate("acme", "t");

        assertEquals("acme", CompanyContext.current());
        assertEquals("acme", new CompanyIdentifierResolver().resolveCurrentTenantIdentifier());
        assertTrue(new CompanyIdentifierResolver().validateExistingCurrentSessions());
    }

    @Test
    void neverFallsBackToDefaultOnAMalformedClaim() {
        TenancyTestSupport.authenticate("ACME corp", "t");

        assertThrows(IllegalArgumentException.class, CompanyContext::current);
    }

    @Test
    void runAsOverridesTheTokenThenRestoresIt() {
        TenancyTestSupport.authenticate("acme", "t");

        String inside = CompanyContext.callAs("globex", CompanyContext::current);

        assertEquals("globex", inside);
        assertEquals("acme", CompanyContext.current());
    }

    @Test
    void runAsNestsAndFallsBackToDefaultWhenBlank() {
        CompanyContext.runAs("acme", () -> {
            assertEquals("acme", CompanyContext.current());
            CompanyContext.runAs(null, () -> assertEquals("default", CompanyContext.current()));
            assertEquals("acme", CompanyContext.current());
        });
        assertEquals("default", CompanyContext.current());
    }

    @Test
    void runAsRefusesAMalformedCompanyAndCleansUp() {
        assertThrows(IllegalArgumentException.class, () -> CompanyContext.runAs("../globex", () -> { }));

        assertEquals("default", CompanyContext.current());
    }

    @Test
    void validatesIdentifiers() {
        assertTrue(CompanyContext.isValid("acme"));
        assertTrue(CompanyContext.isValid("a1-b2"));
        assertFalse(CompanyContext.isValid(null));
        assertFalse(CompanyContext.isValid("a"));
        assertFalse(CompanyContext.isValid("-acme"));
        assertFalse(CompanyContext.isValid("Acme"));
        assertFalse(CompanyContext.isValid("acme)(uid=*"));
        assertFalse(CompanyContext.isValid("a".repeat(41)));
    }
}
