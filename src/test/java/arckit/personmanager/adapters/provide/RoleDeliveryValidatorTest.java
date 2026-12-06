// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.model.AccountKind;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.Scope;
import arckit.personmanager.domain.port.AccountTypeCatalog;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.port.ScopePolicy;

class RoleDeliveryValidatorTest {

    private static final EntitlementRef GROUP = new EntitlementRef("ldap://LDAP01", "arc-readers");

    private final AccountType standard = new AccountType("standard", AccountKind.USER,
            Pattern.compile("(?<identity>I[0-9]{6})"), List.of());
    private final AccountType admin = new AccountType("admin", AccountKind.USER,
            Pattern.compile("adm-(?<identity>I[0-9]{6})"), List.of());
    private final AccountType technical = new AccountType("tech", AccountKind.NON_USER,
            Pattern.compile("svc-.*"), List.of());

    private RoleProvider roles;
    private AccountTypeCatalog catalog;
    private ScopePolicy policy;
    private RoleDeliveryValidator validator;

    @BeforeEach
    void setUp() {
        roles = mock(RoleProvider.class);
        catalog = mock(AccountTypeCatalog.class);
        policy = mock(ScopePolicy.class);
        validator = new RoleDeliveryValidator(roles, catalog, policy);
        when(catalog.findByName("standard")).thenReturn(Optional.of(standard));
        when(catalog.findByName("admin")).thenReturn(Optional.of(admin));
        when(catalog.findByName("tech")).thenReturn(Optional.of(technical));
        when(catalog.findAll()).thenReturn(List.of(standard, admin, technical));
        when(policy.allows(any(), anyString())).thenReturn(true);
    }

    private Role role(String name, String accountType, EntitlementRef... entitlements) {
        Role role = new Role();
        role.setName(name);
        role.setScope(Scope.TIER2);
        role.setAccountType(accountType);
        role.setEntitlements(List.of(entitlements));
        when(roles.findByName(name)).thenReturn(Optional.of(role));
        return role;
    }

    @Test
    void anUnknownRoleIsRefused() {
        when(roles.findByName("ghost")).thenReturn(Optional.empty());

        assertThrows(InvalidAccountException.class, () -> validator.accountTypeFor("ghost", "standard"));
        assertThrows(InvalidAccountException.class, () -> validator.validate("ghost", "standard"));
    }

    @Test
    void theAccountTypeIsTheOneTheRoleDeclares() {
        role("fixed", "admin");

        assertEquals("admin", validator.accountTypeFor("fixed", null));
        assertEquals("admin", validator.accountTypeFor("fixed", " admin "));
        InvalidAccountException error = assertThrows(InvalidAccountException.class,
                () -> validator.accountTypeFor("fixed", "standard"));
        assertEquals("Role fixed delivers accounts of type admin, not standard", error.getMessage());
    }

    @Test
    void aRoleWithoutDeclaredTypeNeedsTheTypeToBeGiven() {
        role("free", null);

        assertEquals("standard", validator.accountTypeFor("free", " standard "));
        InvalidAccountException error = assertThrows(InvalidAccountException.class,
                () -> validator.accountTypeFor("free", "  "));
        assertEquals("An account type is required: role free does not define one", error.getMessage());
    }

    @Test
    void validateRefusesAnUnknownOrNonUserType() {
        role("r", null);

        assertThrows(InvalidAccountException.class, () -> validator.validate("r", "nope"));
        InvalidAccountException error = assertThrows(InvalidAccountException.class, () -> validator.validate("r", "tech"));
        assertEquals("Type tech is not a user account type", error.getMessage());
    }

    @Test
    void validateRefusesAScopeTheTypeDoesNotAllow() {
        role("r", null);
        when(policy.allows(Scope.TIER2, "standard")).thenReturn(false);

        InvalidAccountException error = assertThrows(InvalidAccountException.class,
                () -> validator.validate("r", "standard"));
        assertEquals("A TIER2 role cannot be delivered on an account of type standard", error.getMessage());
    }

    @Test
    void validateAcceptsARoleWithoutEntitlementOnAnyUserType() {
        Role role = role("r", null);

        assertEquals(role, validator.validate("r", "standard"));
    }

    @Test
    void deliverableTypesAreTheDeclaredOneOrTheCompatibleUserTypes() {
        Role fixed = role("fixed", "admin", GROUP);
        Role free = role("free", null, GROUP);
        when(policy.allows(Scope.TIER2, "admin")).thenReturn(false);

        assertEquals(List.of("admin"), validator.deliverableTypes(fixed));
        assertEquals(List.of("standard"), validator.deliverableTypes(free));
    }

    @Test
    void deliverableKeepsAllEntitlementsForAnUnknownType() {
        Role role = role("r", null, GROUP);

        assertEquals(List.of(GROUP), validator.deliverable(role, "unknown"));
    }
}
