// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import secop.idm1.domain.exception.InvalidAccountException;
import secop.idm1.domain.exception.NotFoundException;
import secop.idm1.domain.exception.RoleConflictException;
import secop.idm1.domain.model.EntitlementRef;
import secop.idm1.domain.model.Role;
import secop.idm1.domain.model.Scope;
import secop.idm1.domain.port.ActivityProvider;
import secop.idm1.domain.port.AssignmentProvider;
import secop.idm1.domain.port.RoleProvider;

class HexaRoleServiceTest {

    private static final EntitlementRef ADMINS = new EntitlementRef("ad://DC01", "arc-admins");

    private RoleProvider roles;
    private ActivityProvider activities;
    private AssignmentProvider assignments;
    private HexaRoleService service;

    @BeforeEach
    void setUp() {
        roles = mock(RoleProvider.class);
        activities = mock(ActivityProvider.class);
        assignments = mock(AssignmentProvider.class);
        service = new HexaRoleService(roles, activities, assignments);
        when(roles.save(any(Role.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static Role stored(String name) {
        Role role = new Role();
        role.setId(3L);
        role.setName(name);
        role.setScope(Scope.TIER1);
        role.setEntitlements(List.of(ADMINS));
        return role;
    }

    @Test
    void createsARoleWithTrimmedEntitlements() {
        Role role = service.createRole(" admin ", "  Administrateur ARC ", "tier0",
                List.of(new EntitlementRef(" ad://DC01 ", " arc-admins ")));

        assertEquals("admin", role.getName());
        assertEquals("Administrateur ARC", role.getDescription());
        assertEquals(Scope.TIER0, role.getScope());
        assertEquals(List.of(ADMINS), role.getEntitlements());
        assertNotNull(role.getCreatedAt());
    }

    @Test
    void blankDescriptionIsStoredAsNull() {
        assertNull(service.createRole("reader", "   ", "TIER2", List.of(ADMINS)).getDescription());
    }

    @Test
    void rejectsAnInvalidName() {
        for (String name : new String[] { null, "", "Admin", "-admin", "a b", "x".repeat(101) }) {
            assertThrows(InvalidAccountException.class, () -> service.createRole(name, null, "TIER1", List.of(ADMINS)),
                    "name: " + name);
        }
        verify(roles, never()).save(any());
    }

    @Test
    void rejectsADuplicateName() {
        when(roles.existsByName("admin")).thenReturn(true);

        assertThrows(RoleConflictException.class, () -> service.createRole("admin", null, "TIER1", List.of(ADMINS)));
        verify(roles, never()).save(any());
    }

    @Test
    void rejectsAnUnknownOrMissingScope() {
        assertThrows(InvalidAccountException.class, () -> service.createRole("r", null, "TIER9", List.of(ADMINS)));
        assertThrows(InvalidAccountException.class, () -> service.createRole("r", null, null, List.of(ADMINS)));
    }

    @Test
    void rejectsMissingOrInvalidEntitlements() {
        assertThrows(InvalidAccountException.class, () -> service.createRole("r", null, "TIER1", null));
        assertThrows(InvalidAccountException.class, () -> service.createRole("r", null, "TIER1", List.of()));
        assertThrows(InvalidAccountException.class,
                () -> service.createRole("r", null, "TIER1", List.of(new EntitlementRef("ad://DC01", " "))));
        assertThrows(InvalidAccountException.class,
                () -> service.createRole("r", null, "TIER1", List.of(new EntitlementRef(null, "g"))));
        assertThrows(InvalidAccountException.class,
                () -> service.createRole("r", null, "TIER1", List.of(new EntitlementRef("s", "x".repeat(256)))));
    }

    @Test
    void rejectsDuplicateEntitlementsEvenWithDifferentSpacing() {
        List<EntitlementRef> duplicated = List.of(ADMINS, new EntitlementRef("ad://DC01 ", " arc-admins"));

        assertThrows(InvalidAccountException.class, () -> service.createRole("r", null, "TIER1", duplicated));
    }

    @Test
    void rejectsATooLongDescription() {
        assertThrows(InvalidAccountException.class,
                () -> service.createRole("r", "x".repeat(501), "TIER1", List.of(ADMINS)));
    }

    @Test
    void updatesScopeDescriptionAndEntitlementsButNotTheName() {
        when(roles.findByName("reader")).thenReturn(Optional.of(stored("reader")));
        EntitlementRef readers = new EntitlementRef("ad://DC01", "arc-readers");

        Role updated = service.updateRole("reader", "Lecture", "TIER2", List.of(readers));

        assertEquals("reader", updated.getName());
        assertEquals(3L, updated.getId());
        assertEquals(Scope.TIER2, updated.getScope());
        assertEquals("Lecture", updated.getDescription());
        assertEquals(List.of(readers), updated.getEntitlements());
    }

    @Test
    void updatingAnUnknownRoleFails() {
        when(roles.findByName("absent")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updateRole("absent", null, "TIER1", List.of(ADMINS)));
    }

    @Test
    void deletesAnExistingRoleAndRejectsAnUnknownOne() {
        when(roles.findByName("reader")).thenReturn(Optional.of(stored("reader")));
        when(roles.findByName("absent")).thenReturn(Optional.empty());

        service.deleteRole("reader");

        verify(roles).deleteByName("reader");
        assertThrows(NotFoundException.class, () -> service.deleteRole("absent"));
        verify(roles, never()).deleteByName("absent");
    }

    @Test
    void refusesToDeleteARoleUsedByAnActivityOrAnAssignment() {
        when(roles.findByName("reader")).thenReturn(Optional.of(stored("reader")));
        when(activities.existsByRole("reader")).thenReturn(true);

        assertThrows(RoleConflictException.class, () -> service.deleteRole("reader"));

        when(activities.existsByRole("reader")).thenReturn(false);
        when(assignments.existsByRole("reader")).thenReturn(true);

        assertThrows(RoleConflictException.class, () -> service.deleteRole("reader"));
        verify(roles, never()).deleteByName("reader");
    }

    @Test
    void listsAndGetsRoles() {
        when(roles.findAll()).thenReturn(List.of(stored("admin"), stored("reader")));
        when(roles.findByName("admin")).thenReturn(Optional.of(stored("admin")));

        assertEquals(2, service.getRoles().size());
        assertEquals("admin", service.getRole("admin").getName());
        assertThrows(NotFoundException.class, () -> service.getRole("absent"));
    }
}
