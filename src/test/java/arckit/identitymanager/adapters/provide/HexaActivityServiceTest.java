// SPDX-FileCopyrightText: 2026 DÃ©dale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.RoleConflictException;
import arckit.identitymanager.domain.model.AccountKind;
import arckit.identitymanager.domain.model.AccountType;
import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.model.Scope;
import arckit.identitymanager.domain.port.AccountTypeCatalog;
import arckit.identitymanager.domain.port.ActivityProvider;
import arckit.identitymanager.domain.port.AssignmentProvider;
import arckit.identitymanager.domain.port.RoleProvider;
import arckit.identitymanager.domain.port.ScopePolicy;
import arckit.identitymanager.domain.service.RightsManager;

class HexaActivityServiceTest {

    private ActivityProvider activities;
    private AssignmentProvider assignments;
    private RoleProvider roles;
    private AccountTypeCatalog catalog;
    private ScopePolicy policy;
    private RightsManager rights;
    private HexaActivityService service;

    @BeforeEach
    void setUp() {
        activities = mock(ActivityProvider.class);
        assignments = mock(AssignmentProvider.class);
        roles = mock(RoleProvider.class);
        catalog = mock(AccountTypeCatalog.class);
        policy = mock(ScopePolicy.class);
        rights = mock(RightsManager.class);
        service = new HexaActivityService(activities, assignments,
                new RoleDeliveryValidator(roles, catalog, policy), rights);
        Role role = new Role();
        role.setName("dev");
        role.setScope(Scope.TIER2);
        when(roles.findByName("dev")).thenReturn(Optional.of(role));
        when(catalog.findByName("standard")).thenReturn(Optional.of(type(AccountKind.USER)));
        when(policy.allows(Scope.TIER2, "standard")).thenReturn(true);
        when(activities.save(any(Activity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static AccountType type(AccountKind kind) {
        return new AccountType("t", kind, java.util.regex.Pattern.compile(".*"), List.of());
    }

    private static Activity existing() {
        Activity activity = new Activity();
        activity.setName("build");
        activity.setLines(List.of(new ActivityLine("dev", "standard")));
        return activity;
    }

    private static List<ActivityLine> lines() {
        return List.of(new ActivityLine(" dev ", " standard "));
    }

    @Test
    void createsAnActivityWithTrimmedLines() {
        Activity created = service.createActivity(" build ", "  Construire  ", lines());

        assertEquals("build", created.getName());
        assertEquals("Construire", created.getDescription());
        assertEquals(List.of(new ActivityLine("dev", "standard")), created.getLines());
        assertTrue(created.getCreatedAt() != null);
    }

    @Test
    void aBlankDescriptionIsDropped() {
        assertEquals(null, service.createActivity("build", "  ", lines()).getDescription());
        assertEquals(null, service.createActivity("build", null, lines()).getDescription());
    }

    @Test
    void rejectsInvalidActivities() {
        assertThrows(InvalidAccountException.class, () -> service.createActivity("Bad Name", null, lines()));
        assertThrows(InvalidAccountException.class, () -> service.createActivity(null, null, lines()));
        assertThrows(InvalidAccountException.class, () -> service.createActivity("build", null, null));
        assertThrows(InvalidAccountException.class, () -> service.createActivity("build", null, List.of()));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("build", "x".repeat(501), lines()));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("build", null, List.of(new ActivityLine(" ", "standard"))));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("build", null, List.of(new ActivityLine("dev", null))));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("build", null, java.util.Collections.singletonList(null)));
        assertThrows(InvalidAccountException.class, () -> service.createActivity("build", null,
                List.of(new ActivityLine("dev", "standard"), new ActivityLine("dev", "standard"))));
        verify(activities, never()).save(any());
    }

    @Test
    void rejectsLinesThatCannotBeDelivered() {
        when(roles.findByName("ghost")).thenReturn(Optional.empty());
        when(catalog.findByName("ghost")).thenReturn(Optional.empty());
        when(catalog.findByName("service")).thenReturn(Optional.of(type(AccountKind.NON_USER)));
        when(policy.allows(Scope.TIER2, "admin")).thenReturn(false);
        when(catalog.findByName("admin")).thenReturn(Optional.of(type(AccountKind.USER)));

        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("a", null, List.of(new ActivityLine("ghost", "standard"))));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("a", null, List.of(new ActivityLine("dev", "ghost"))));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("a", null, List.of(new ActivityLine("dev", "service"))));
        assertThrows(InvalidAccountException.class,
                () -> service.createActivity("a", null, List.of(new ActivityLine("dev", "admin"))));
    }

    @Test
    void refusesADuplicateName() {
        when(activities.existsByName("build")).thenReturn(true);

        assertThrows(RoleConflictException.class, () -> service.createActivity("build", null, lines()));
    }

    @Test
    void readsActivities() {
        when(activities.findAll()).thenReturn(List.of(existing()));
        when(activities.findByName("build")).thenReturn(Optional.of(existing()));
        when(activities.findByName("absent")).thenReturn(Optional.empty());

        assertEquals(1, service.getActivities().size());
        assertEquals("build", service.getActivity("build").getName());
        assertThrows(NotFoundException.class, () -> service.getActivity("absent"));
    }

    @Test
    void updatingAnActivityRecalculatesTheRightsOfItsAssignees() {
        when(activities.findByName("build")).thenReturn(Optional.of(existing()));
        Assignment first = new Assignment();
        first.setEmployeeId("I000001");
        Assignment second = new Assignment();
        second.setEmployeeId("I000001");
        Assignment third = new Assignment();
        third.setEmployeeId("I000002");
        when(assignments.findByActivity("build")).thenReturn(List.of(first, second, third));

        Activity updated = service.updateActivity("build", "Nouvelle", lines());

        assertEquals("Nouvelle", updated.getDescription());
        verify(rights).reconcile("I000001");
        verify(rights).reconcile("I000002");
        verify(rights, org.mockito.Mockito.times(2)).reconcile(anyString());
    }

    @Test
    void updatingAnUnknownActivityFails() {
        when(activities.findByName("absent")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updateActivity("absent", null, lines()));
    }

    @Test
    void anActivityInUseCannotBeDeleted() {
        when(activities.findByName("build")).thenReturn(Optional.of(existing()));
        when(assignments.existsByActivity("build")).thenReturn(true);

        assertThrows(RoleConflictException.class, () -> service.deleteActivity("build"));
        verify(activities, never()).deleteByName(anyString());
    }

    @Test
    void deletesAnUnusedActivity() {
        when(activities.findByName("build")).thenReturn(Optional.of(existing()));

        service.deleteActivity("build");

        verify(activities).deleteByName("build");
    }
}
