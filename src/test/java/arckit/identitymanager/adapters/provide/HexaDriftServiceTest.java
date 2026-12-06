// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Account;
import arckit.identitymanager.domain.model.Drift;
import arckit.identitymanager.domain.model.DriftKind;
import arckit.identitymanager.domain.model.EffectiveRight;
import arckit.identitymanager.domain.model.EntitlementRef;
import arckit.identitymanager.domain.model.EntitlementTreatment;
import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.model.ObservedMembership;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.port.AccountProvider;
import arckit.identitymanager.domain.port.DirectoryObservationProvider;
import arckit.identitymanager.domain.port.EffectiveRightProvider;
import arckit.identitymanager.domain.port.RoleProvider;

class HexaDriftServiceTest {

    private static final OffsetDateTime AT = OffsetDateTime.parse("2026-12-06T10:00:00Z");

    private DirectoryObservationProvider observations;
    private RoleProvider roles;
    private AccountProvider accounts;
    private EffectiveRightProvider rights;
    private HexaDriftService service;

    private final List<ObservedEntitlement> groups = new ArrayList<>();
    private final List<ObservedMembership> memberships = new ArrayList<>();
    private final List<Role> roleList = new ArrayList<>();
    private final List<Account> accountList = new ArrayList<>();
    private final List<EffectiveRight> rightList = new ArrayList<>();

    @BeforeEach
    void setUp() {
        observations = mock(DirectoryObservationProvider.class);
        roles = mock(RoleProvider.class);
        accounts = mock(AccountProvider.class);
        rights = mock(EffectiveRightProvider.class);
        service = new HexaDriftService(observations, roles, accounts, rights);
        when(observations.findAllEntitlements()).thenReturn(groups);
        when(observations.findAllMemberships()).thenReturn(memberships);
        when(roles.findAll()).thenReturn(roleList);
        when(accounts.findAll(null, null, false)).thenReturn(accountList);
        when(rights.findAll()).thenReturn(rightList);

        roleList.add(role("compta", "Compta-Lecture"));
        Account alice = new Account();
        alice.setIdentifier("alice");
        alice.setIdentity("I000001");
        accountList.add(alice);
    }

    private static Role role(String name, String group) {
        Role role = new Role();
        role.setName(name);
        role.setEntitlements(List.of(new EntitlementRef("ldap://L", group)));
        return role;
    }

    private static ObservedEntitlement group(String name, String origin, boolean deleted) {
        ObservedEntitlement group = new ObservedEntitlement();
        group.setSystem("ldap://L");
        group.setName(name);
        group.setOrigin(origin);
        group.setDeleted(deleted);
        group.setLastEventAt(AT);
        return group;
    }

    private static ObservedMembership member(String member, String display, String group, String origin,
            boolean present) {
        ObservedMembership membership = new ObservedMembership();
        membership.setSystem("ldap://L");
        membership.setMember(member);
        membership.setMemberDisplayName(display);
        membership.setEntitlement(group);
        membership.setOrigin(origin);
        membership.setPresent(present);
        membership.setLastEventAt(AT);
        return membership;
    }

    private void grant(String account, String role, LocalDate end) {
        EffectiveRight right = new EffectiveRight();
        right.setEmployeeId("I000001");
        right.setRole(role);
        right.setAccount(account);
        right.setStartDate(LocalDate.now().minusDays(30));
        right.setEndDate(end);
        rightList.add(right);
    }

    @Test
    void reportsAGroupCreatedOutsideArcThatNoRoleReferences() {
        groups.add(group("shadow-admins", "external", false));

        List<Drift> drifts = service.getDrifts();

        assertEquals(1, drifts.size());
        assertEquals(DriftKind.UNMANAGED_ENTITLEMENT, drifts.get(0).kind());
        assertEquals("shadow-admins", drifts.get(0).entitlement());
        assertTrue(drifts.get(0).roles().isEmpty());
    }

    @Test
    void reportsAGroupWhoseOriginTheAgentDoesNotGive() {
        groups.add(group("shadow-admins", null, false));

        assertEquals(DriftKind.UNMANAGED_ENTITLEMENT, service.getDrifts().get(0).kind());
    }

    @Test
    void ignoresGroupsArcWroteAndGroupsAnotherRoleReferences() {
        groups.add(group("created-by-arc", "arc-agent", false));
        groups.add(group("compta-lecture", "external", false));
        groups.add(group("catch-up-group", "catch-up", false));

        assertTrue(service.getDrifts().isEmpty());
    }

    @Test
    void reportsTheDeletionOfAGroupARoleReferences() {
        groups.add(group("compta-lecture", "external", true));

        List<Drift> drifts = service.getDrifts();

        assertEquals(1, drifts.size());
        assertEquals(DriftKind.DELETED_ENTITLEMENT, drifts.get(0).kind());
        assertEquals(List.of("compta"), drifts.get(0).roles());
    }

    @Test
    void doesNotReportTheDeletionOfAGroupNoRoleReferences() {
        groups.add(group("orphan", "external", true));

        assertTrue(service.getDrifts().isEmpty());
    }

    @Test
    void aTreatedGroupIsNoLongerAnOrphan() {
        ObservedEntitlement attached = group("shadow-admins", "external", false);
        attached.setTreatment(EntitlementTreatment.PRODUCT);
        attached.setProduct("Compta");
        ObservedEntitlement transverse = group("all-staff", "external", false);
        transverse.setTreatment(EntitlementTreatment.TRANSVERSAL);
        groups.add(attached);
        groups.add(transverse);
        groups.add(group("still-orphan", "external", false));

        List<Drift> drifts = service.getDrifts();

        assertEquals(1, drifts.size());
        assertEquals("still-orphan", drifts.get(0).entitlement());
    }

    @Test
    void listsTheObservedGroupsWithoutTheDeletedOnes() {
        groups.add(group("alive", "external", false));
        groups.add(group("gone", "external", true));

        List<ObservedEntitlement> listed = service.getEntitlements();

        assertEquals(1, listed.size());
        assertEquals("alive", listed.get(0).getName());
    }

    @Test
    void attachesAnOrphanToAProduct() {
        ObservedEntitlement orphan = group("shadow-admins", "external", false);
        when(observations.findEntitlement("ldap://L", "shadow-admins")).thenReturn(Optional.of(orphan));
        when(observations.save(orphan)).thenReturn(orphan);

        ObservedEntitlement treated = service.treat("ldap://L", "shadow-admins", EntitlementTreatment.PRODUCT,
                "  Compta ");

        assertEquals(EntitlementTreatment.PRODUCT, treated.getTreatment());
        assertEquals("Compta", treated.getProduct());
        assertNotNull(treated.getTreatedAt());
    }

    @Test
    void aTransverseGroupKeepsNoProduct() {
        ObservedEntitlement orphan = group("all-staff", "external", false);
        orphan.setProduct("old");
        when(observations.findEntitlement("ldap://L", "all-staff")).thenReturn(Optional.of(orphan));
        when(observations.save(orphan)).thenReturn(orphan);

        ObservedEntitlement treated = service.treat("ldap://L", "all-staff", EntitlementTreatment.TRANSVERSAL, "x");

        assertEquals(EntitlementTreatment.TRANSVERSAL, treated.getTreatment());
        assertNull(treated.getProduct());
    }

    @Test
    void refusesATreatmentWithoutTypeOrWithoutProduct() {
        assertThrows(InvalidAccountException.class, () -> service.treat("ldap://L", "g", null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.treat("ldap://L", "g", EntitlementTreatment.PRODUCT, null));
        assertThrows(InvalidAccountException.class,
                () -> service.treat("ldap://L", "g", EntitlementTreatment.PRODUCT, " "));
        verify(observations, never()).save(any(ObservedEntitlement.class));
    }

    @Test
    void refusesToTreatAnUnknownOrDeletedGroup() {
        when(observations.findEntitlement("ldap://L", "ghost")).thenReturn(Optional.empty());
        when(observations.findEntitlement("ldap://L", "gone"))
                .thenReturn(Optional.of(group("gone", "external", true)));

        assertThrows(NotFoundException.class,
                () -> service.treat("ldap://L", "ghost", EntitlementTreatment.TRANSVERSAL, null));
        assertThrows(NotFoundException.class,
                () -> service.treat("ldap://L", "gone", EntitlementTreatment.TRANSVERSAL, null));
        verify(observations, never()).save(any(ObservedEntitlement.class));
    }

    @Test
    void cancelingATreatmentMakesTheGroupAnOrphanAgain() {
        ObservedEntitlement treated = group("shadow-admins", "external", false);
        treated.setTreatment(EntitlementTreatment.PRODUCT);
        treated.setProduct("Compta");
        treated.setTreatedAt(AT);
        when(observations.findEntitlement("ldap://L", "shadow-admins")).thenReturn(Optional.of(treated));
        when(observations.save(treated)).thenReturn(treated);

        ObservedEntitlement result = service.untreat("ldap://L", "shadow-admins");

        assertNull(result.getTreatment());
        assertNull(result.getProduct());
        assertNull(result.getTreatedAt());
        groups.add(result);
        assertEquals(DriftKind.UNMANAGED_ENTITLEMENT, service.getDrifts().get(0).kind());
    }

    @Test
    void cancelingTheTreatmentOfAnUnknownGroupIsRefused() {
        when(observations.findEntitlement("ldap://L", "ghost")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.untreat("ldap://L", "ghost"));
    }

    @Test
    void reportsAMemberAddedDirectlyToAGroupOfARole() {
        memberships.add(member("uid=alice,ou=people,dc=x", "alice", "compta-lecture", "external", true));

        List<Drift> drifts = service.getDrifts();

        assertEquals(1, drifts.size());
        Drift drift = drifts.get(0);
        assertEquals(DriftKind.UNJUSTIFIED_MEMBERSHIP, drift.kind());
        assertEquals("alice", drift.account());
        assertEquals("I000001", drift.employeeId());
        assertEquals(List.of("compta"), drift.roles());
    }

    @Test
    void reportsAnUnknownMemberOfAGroupOfARole() {
        memberships.add(member("uid=mallory,ou=people,dc=x", "mallory", "COMPTA-LECTURE", "external", true));

        Drift drift = service.getDrifts().get(0);

        assertEquals(DriftKind.UNJUSTIFIED_MEMBERSHIP, drift.kind());
        assertNull(drift.account());
        assertNull(drift.employeeId());
    }

    @Test
    void acceptsAMemberWhoseRightJustifiesTheGroup() {
        grant("alice", "compta", null);
        memberships.add(member("uid=alice,ou=people,dc=x", "alice", "compta-lecture", "external", true));

        assertTrue(service.getDrifts().isEmpty());
    }

    @Test
    void anExpiredRightNoLongerJustifiesAMember() {
        grant("alice", "compta", LocalDate.now().minusDays(1));
        memberships.add(member("uid=alice,ou=people,dc=x", "alice", "compta-lecture", "external", true));

        assertEquals(DriftKind.UNJUSTIFIED_MEMBERSHIP, service.getDrifts().get(0).kind());
    }

    @Test
    void ignoresMembershipsArcWroteAndMembersOfGroupsNoRoleReferences() {
        memberships.add(member("uid=alice", "alice", "compta-lecture", "arc-agent", true));
        memberships.add(member("uid=alice", "alice", "other-group", "external", true));

        assertTrue(service.getDrifts().isEmpty());
    }

    @Test
    void reportsAMemberRemovedDirectlyFromAGroupHisRightGives() {
        grant("alice", "compta", null);
        memberships.add(member("uid=alice,ou=people,dc=x", "alice", "compta-lecture", "external", false));

        List<Drift> drifts = service.getDrifts();

        assertEquals(1, drifts.size());
        assertEquals(DriftKind.REMOVED_MEMBERSHIP, drifts.get(0).kind());
        assertEquals("alice", drifts.get(0).account());
    }

    @Test
    void doesNotReportARemovalNoRightExpects() {
        memberships.add(member("uid=alice,ou=people,dc=x", "alice", "compta-lecture", "external", false));

        assertTrue(service.getDrifts().isEmpty());
    }

    @Test
    void doesNotReportTheMembersOfADeletedGroupSeparately() {
        groups.add(group("compta-lecture", "arc-agent", true));
        memberships.add(member("uid=mallory", "mallory", "compta-lecture", "external", true));

        assertTrue(service.getDrifts().isEmpty());
    }
}
