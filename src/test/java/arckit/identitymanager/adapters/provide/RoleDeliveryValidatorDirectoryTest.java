// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.model.AccountKind;
import arckit.identitymanager.domain.model.AccountType;
import arckit.identitymanager.domain.model.EntitlementRef;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.model.Scope;
import arckit.identitymanager.domain.port.AccountTypeCatalog;
import arckit.identitymanager.domain.port.RoleProvider;
import arckit.identitymanager.domain.port.ScopePolicy;

/** Un type de compte rattaché à un annuaire ne livre que les droits de cet annuaire. */
class RoleDeliveryValidatorDirectoryTest {

    private static final EntitlementRef AD = new EntitlementRef("ad://AD01", "ad-group");
    private static final EntitlementRef LDAP = new EntitlementRef("ldap://LDAP01", "ldap-group");

    private final AccountType adType = new AccountType("ad-standard", AccountKind.USER,
            Pattern.compile("(?<identity>I[0-9]{6})"), List.of(), null, null, "ad://AD01");
    private final AccountType freeType = new AccountType("standard", AccountKind.USER,
            Pattern.compile("(?<identity>I[0-9]{6})"), List.of());

    private RoleDeliveryValidator validator(Role role) {
        RoleProvider roles = mock(RoleProvider.class);
        when(roles.findByName(role.getName())).thenReturn(Optional.of(role));
        AccountTypeCatalog catalog = mock(AccountTypeCatalog.class);
        when(catalog.findByName("ad-standard")).thenReturn(Optional.of(adType));
        when(catalog.findByName("standard")).thenReturn(Optional.of(freeType));
        ScopePolicy policy = mock(ScopePolicy.class);
        when(policy.allows(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(true);
        return new RoleDeliveryValidator(roles, catalog, policy);
    }

    private static Role role(String name, EntitlementRef... entitlements) {
        Role role = new Role();
        role.setName(name);
        role.setScope(Scope.TIER2);
        role.setEntitlements(List.of(entitlements));
        return role;
    }

    @Test
    void keepsOnlyTheEntitlementsOfTheAccountDirectory() {
        Role mixed = role("mixed", AD, LDAP);
        RoleDeliveryValidator validator = validator(mixed);

        assertEquals(List.of(AD), validator.deliverable(mixed, "ad-standard"));
        assertEquals(List.of(AD, LDAP), validator.deliverable(mixed, "standard"));
    }

    @Test
    void rejectsARoleWithNothingToDeliverInTheDirectory() {
        Role ldapOnly = role("ldap-only", LDAP);
        RoleDeliveryValidator validator = validator(ldapOnly);

        assertThrows(InvalidAccountException.class, () -> validator.validate("ldap-only", "ad-standard"));
        assertEquals(ldapOnly, validator.validate("ldap-only", "standard"));
    }

    @Test
    void acceptsARoleThatHasAnEntitlementInTheDirectory() {
        Role mixed = role("mixed", AD, LDAP);

        assertEquals(mixed, validator(mixed).validate("mixed", "ad-standard"));
    }
}
