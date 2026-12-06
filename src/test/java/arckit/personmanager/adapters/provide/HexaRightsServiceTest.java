// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.AccountLifecycle;
import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.AccountSchedule;
import arckit.personmanager.domain.model.AccountSource;
import arckit.personmanager.domain.model.Activity;
import arckit.personmanager.domain.model.ActivityLine;
import arckit.personmanager.domain.model.Assignment;
import arckit.personmanager.domain.model.AssignmentOrder;
import arckit.personmanager.domain.model.AssignmentOrder.Action;
import arckit.personmanager.domain.model.AssignmentSource;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.EffectiveRight;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.Scope;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.ActivityProvider;
import arckit.personmanager.domain.port.AssignmentProvider;
import arckit.personmanager.domain.port.ContractProvider;
import arckit.personmanager.domain.port.EffectiveRightProvider;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.OrderPublisher;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.service.AccountManager;
import arckit.personmanager.domain.service.OrderSchedule;

/** Scénarios de frise : contrats successifs, qui se chevauchent, qui se suivent, raccourcis ou annulés. */
class HexaRightsServiceTest {

    private static final String EMPLOYEE = "I000001";
    private static final EntitlementRef DEV_TEAM = new EntitlementRef("ldap://ldap1", "dev-team");
    private static final EntitlementRef OPS_A = new EntitlementRef("ldap://ldap1", "ops-a");
    private static final EntitlementRef OPS_B = new EntitlementRef("ldap://ldap1", "ops-b");

    // « Aujourd'hui » : 15 juin 2026.
    private final OrderSchedule schedule = new OrderSchedule(
            Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC), ZoneOffset.UTC);

    private final Map<Long, Assignment> assignmentStore = new HashMap<>();
    private final Map<Long, EffectiveRight> rightStore = new HashMap<>();
    private final Map<Long, Contract> contractStore = new HashMap<>();
    private final Map<String, Account> accountStore = new HashMap<>();
    private final List<AssignmentOrder> submitted = new ArrayList<>();
    private final List<UUID> cancelled = new ArrayList<>();
    private final List<String> deletedAccounts = new ArrayList<>();
    private long sequence = 100;

    private ActivityProvider activities;
    private RoleProvider roles;
    private IdentityProvider identities;
    private AccountManager accountManager;
    private RoleDeliveryValidator validator;
    private HexaRightsService service;

    @BeforeEach
    void setUp() {
        activities = mock(ActivityProvider.class);
        roles = mock(RoleProvider.class);
        identities = mock(IdentityProvider.class);
        accountManager = mock(AccountManager.class);
        validator = mock(RoleDeliveryValidator.class);
        when(validator.deliverable(any(), anyString())).thenAnswer(i -> i.<Role>getArgument(0).getEntitlements());
        when(identities.existsByEmployeeId(EMPLOYEE)).thenReturn(true);
        role("dev", Scope.TIER2, DEV_TEAM);
        role("ops", Scope.TIER0, OPS_A, OPS_B);
        activity("build", new ActivityLine("dev", "standard"));
        activity("run", new ActivityLine("ops", "admin"), new ActivityLine("dev", "standard"));
        activity("ops-only", new ActivityLine("ops", "admin"));

        when(accountManager.createAccount(any(), anyString(), eq(EMPLOYEE), any(), any(AccountSchedule.class)))
                .thenAnswer(i -> {
                    AccountSchedule plan = i.getArgument(4);
                    Account account = new Account();
                    account.setIdentifier("acc-" + i.getArgument(1));
                    account.setType(i.getArgument(1));
                    account.setIdentity(EMPLOYEE);
                    account.setSource(AccountSource.API);
                    account.setStartDate(plan.startDate());
                    account.setEnableDate(plan.enableDate());
                    account.setDisableDate(plan.disableDate());
                    account.setEndDate(plan.endDate());
                    accountStore.put(account.getIdentifier(), account);
                    return account;
                });
        when(accountManager.updateSchedule(anyString(), any(AccountSchedule.class))).thenAnswer(i -> {
            Account account = accountStore.get(i.<String>getArgument(0));
            AccountSchedule plan = i.getArgument(1);
            account.setStartDate(plan.startDate());
            account.setEnableDate(plan.enableDate());
            account.setDisableDate(plan.disableDate());
            account.setEndDate(plan.endDate());
            return account;
        });
        when(validator.accountTypeFor(anyString(), any())).thenAnswer(i -> {
            if (i.getArgument(1) == null) {
                throw new InvalidAccountException("An account type is required");
            }
            return i.<String>getArgument(1).trim();
        });
        org.mockito.Mockito.doAnswer(i -> {
            deletedAccounts.add(i.getArgument(0));
            accountStore.remove(i.<String>getArgument(0));
            return null;
        }).when(accountManager).deleteAccount(anyString());

        service = new HexaRightsService(new FakeAssignments(), new FakeRights(), activities, roles,
                new FakeContracts(), identities, new FakeAccounts(), accountManager, validator,
                new RecordingPublisher(), schedule);
    }

    private void role(String name, Scope scope, EntitlementRef... entitlements) {
        Role role = new Role();
        role.setName(name);
        role.setScope(scope);
        role.setEntitlements(List.of(entitlements));
        when(roles.findByName(name)).thenReturn(Optional.of(role));
    }

    private void activity(String name, ActivityLine... lines) {
        Activity activity = new Activity();
        activity.setName(name);
        activity.setLines(List.of(lines));
        when(activities.findByName(name)).thenReturn(Optional.of(activity));
    }

    private Contract contract(long id, LocalDate start, LocalDate end) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setEmployeeId(EMPLOYEE);
        contract.setType("contractor");
        contract.setStartDate(start);
        contract.setEndDate(end);
        contractStore.put(id, contract);
        return contract;
    }

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    private static AccountSchedule plan(LocalDate start, LocalDate end) {
        return new AccountSchedule(start, null, null, end);
    }

    private void lifecycle(String roleName, AccountLifecycle lifecycle) {
        roles.findByName(roleName).orElseThrow().setLifecycle(lifecycle);
    }

    private static OffsetDateTime at(int month, int day) {
        return d(month, day).atStartOfDay(ZoneOffset.UTC).toOffsetDateTime();
    }

    private EffectiveRight right(String role) {
        List<EffectiveRight> found = rightStore.values().stream().filter(r -> r.getRole().equals(role)).toList();
        assertEquals(1, found.size(), "rights of " + role);
        return found.get(0);
    }

    private List<AssignmentOrder> orders(Action action, EntitlementRef entitlement) {
        return submitted.stream().filter(o -> o.action() == action && o.entitlement().equals(entitlement)).toList();
    }

    @Test
    void anActivityOnTheCurrentContractGrantsItsRolesOnAnAutomaticAccount() {
        contract(1, d(1, 1), null);

        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "run", null, null);

        assertEquals(AssignmentSource.ACTIVITY, assignment.getSource());
        assertEquals(2, rightStore.size());
        EffectiveRight ops = right("ops");
        assertEquals("admin", ops.getAccountType());
        assertEquals("acc-admin", ops.getAccount());
        assertEquals(d(1, 1), ops.getStartDate());
        assertNull(ops.getEndDate());
        assertEquals(2, ops.getAddOrderIds().size());
        assertTrue(ops.getRemoveOrderIds().isEmpty());
        // Un ordre d'ajout par droit du rôle, exécuté tout de suite puisque le contrat a commencé.
        assertEquals(1, orders(Action.ADD, OPS_A).size());
        assertEquals(1, orders(Action.ADD, OPS_B).size());
        assertEquals(1, orders(Action.ADD, DEV_TEAM).size());
        AssignmentOrder add = orders(Action.ADD, OPS_A).get(0);
        assertEquals("acc-admin", add.account());
        assertEquals("admin", add.accountType());
        assertEquals(schedule.now(), add.executeAt());
        // Les comptes manquants sont créés avec la validité des droits, et marqués ACTIVITY.
        verify(accountManager).createAccount(null, "admin", EMPLOYEE, null, plan(d(1, 1), null));
        verify(accountManager).createAccount(null, "standard", EMPLOYEE, null, plan(d(1, 1), null));
        assertEquals(AccountSource.ACTIVITY, accountStore.get("acc-admin").getSource());
        assertEquals(AccountSource.ACTIVITY, accountStore.get("acc-standard").getSource());
    }

    @Test
    void successiveContractsLoseTheFirstRightsThenGainTheNewOnes() {
        contract(1, d(1, 1), d(6, 30));
        contract(2, d(7, 1), null);

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        service.assignActivity(EMPLOYEE, 2L, "ops-only", null, null);

        // Les droits du premier contrat s'arrêtent à sa fin : retrait au début du jour suivant.
        EffectiveRight dev = right("dev");
        assertEquals(d(6, 30), dev.getEndDate());
        assertEquals(1, dev.getRemoveOrderIds().size());
        assertEquals(at(7, 1), orders(Action.REMOVE, DEV_TEAM).get(0).executeAt());
        verify(accountManager).createAccount(null, "standard", EMPLOYEE, null, plan(d(1, 1), d(6, 30)));
        // Ceux du nouveau contrat arrivent à sa date de début.
        EffectiveRight ops = right("ops");
        assertEquals(d(7, 1), ops.getStartDate());
        assertNull(ops.getEndDate());
        assertEquals(at(7, 1), orders(Action.ADD, OPS_A).get(0).executeAt());
        assertEquals(at(7, 1), orders(Action.ADD, OPS_B).get(0).executeAt());
        verify(accountManager).createAccount(null, "admin", EMPLOYEE, null, plan(d(7, 1), null));
    }

    @Test
    void overlappingContractsCumulateTheirRightsWithoutRemovingTheSharedOne() {
        contract(1, d(1, 1), d(7, 31));
        contract(2, d(6, 1), d(12, 31));

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        UUID firstRemoval = right("dev").getRemoveOrderIds().get(0);
        Assignment second = service.assignActivity(EMPLOYEE, 2L, "run", null, null);

        // Le droit commun couvre les deux contrats sans interruption : ni doublon d'ajout, ni retrait intermédiaire.
        EffectiveRight dev = right("dev");
        assertEquals(d(1, 1), dev.getStartDate());
        assertEquals(d(12, 31), dev.getEndDate());
        assertEquals(1, orders(Action.ADD, DEV_TEAM).size());
        assertTrue(cancelled.contains(firstRemoval));
        assertEquals(1, dev.getRemoveOrderIds().size());
        assertEquals(1, orders(Action.REMOVE, DEV_TEAM).stream()
                .filter(o -> o.executeAt().equals(at(12, 31).plusDays(1))).count());
        // Le droit propre au second contrat s'ajoute, déjà dû puisque le contrat a commencé.
        EffectiveRight ops = right("ops");
        assertEquals(d(6, 1), ops.getStartDate());
        assertEquals(d(12, 31), ops.getEndDate());
        assertEquals(schedule.now(), orders(Action.ADD, OPS_A).get(0).executeAt());

        // Retirer le second contrat : ses droits propres partent, le droit commun retrouve la fin du premier.
        service.removeAssignment(EMPLOYEE, second.getId());

        assertEquals(1, rightStore.size());
        assertEquals(d(7, 31), right("dev").getEndDate());
        List<AssignmentOrder> removals = orders(Action.REMOVE, OPS_A);
        assertEquals(schedule.now(), removals.get(removals.size() - 1).executeAt());
        assertEquals(List.of("acc-admin"), deletedAccounts);
    }

    @Test
    void contiguousContractsKeepTheSameRightWithoutAGap() {
        contract(1, d(1, 1), d(6, 30));
        contract(2, d(7, 1), null);

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        UUID firstRemoval = right("dev").getRemoveOrderIds().get(0);
        service.assignActivity(EMPLOYEE, 2L, "build", null, null);

        EffectiveRight dev = right("dev");
        assertEquals(d(1, 1), dev.getStartDate());
        assertNull(dev.getEndDate());
        assertTrue(dev.getRemoveOrderIds().isEmpty());
        assertTrue(cancelled.contains(firstRemoval));
        assertEquals(1, orders(Action.ADD, DEV_TEAM).size());
        // Le compte automatique, désormais sans fin, est prolongé.
        verify(accountManager).updateSchedule("acc-standard", plan(d(1, 1), null));
    }

    @Test
    void aGapBetweenContractsRemovesThenGrantsAgain() {
        contract(1, d(1, 1), d(6, 30));
        contract(2, d(8, 1), null);

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        service.assignActivity(EMPLOYEE, 2L, "build", null, null);

        List<EffectiveRight> rights = rightStore.values().stream().sorted(
                (a, b) -> a.getStartDate().compareTo(b.getStartDate())).toList();
        assertEquals(2, rights.size());
        assertEquals(d(6, 30), rights.get(0).getEndDate());
        assertEquals(d(8, 1), rights.get(1).getStartDate());
        assertNull(rights.get(1).getEndDate());
        assertEquals(at(7, 1), orders(Action.REMOVE, DEV_TEAM).get(0).executeAt());
        assertEquals(at(8, 1), orders(Action.ADD, DEV_TEAM).get(1).executeAt());
    }

    @Test
    void aFutureAssignmentIsCancelledWithoutRemovingAnything() {
        contract(3, d(9, 1), null);

        Assignment assignment = service.assignActivity(EMPLOYEE, 3L, "ops-only", null, null);
        List<UUID> pending = new ArrayList<>(right("ops").getAddOrderIds());
        assertEquals(at(9, 1), orders(Action.ADD, OPS_A).get(0).executeAt());

        service.removeAssignment(EMPLOYEE, assignment.getId());

        assertTrue(rightStore.isEmpty());
        assertTrue(cancelled.containsAll(pending));
        assertTrue(orders(Action.REMOVE, OPS_A).isEmpty());
        assertEquals(List.of("acc-admin"), deletedAccounts);
    }

    @Test
    void narrowingTheDatesOfAnAssignmentShortensTheRightAndTheAutomaticAccount() {
        contract(1, d(1, 1), null);
        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        service.updateAssignmentDates(EMPLOYEE, assignment.getId(), null, d(6, 30));

        assertEquals(d(6, 30), right("dev").getEndDate());
        assertEquals(at(7, 1), orders(Action.REMOVE, DEV_TEAM).get(0).executeAt());
        verify(accountManager).updateSchedule("acc-standard", plan(d(1, 1), d(6, 30)));

        // Étendre à nouveau annule le retrait planifié.
        UUID removal = right("dev").getRemoveOrderIds().get(0);
        service.updateAssignmentDates(EMPLOYEE, assignment.getId(), null, null);

        assertNull(right("dev").getEndDate());
        assertTrue(cancelled.contains(removal));
        assertTrue(right("dev").getRemoveOrderIds().isEmpty());
    }

    @Test
    void shorteningTheContractShortensTheRight() {
        Contract contract = contract(1, d(1, 1), null);
        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        contract.setEndDate(d(8, 31));
        service.reconcile(EMPLOYEE);

        assertEquals(d(8, 31), right("dev").getEndDate());
        assertEquals(at(9, 1), orders(Action.REMOVE, DEV_TEAM).get(0).executeAt());
    }

    @Test
    void deletingTheContractRemovesTheRightsItJustified() {
        contract(1, d(1, 1), null);
        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        contractStore.remove(1L);
        service.reconcile(EMPLOYEE);

        assertTrue(rightStore.isEmpty());
        assertEquals(1, orders(Action.REMOVE, DEV_TEAM).size());
        assertEquals(List.of("acc-standard"), deletedAccounts);
    }

    @Test
    void aRightWhosePeriodIsOverIsKeptAsHistory() {
        contract(1, d(1, 1), d(3, 31));
        EffectiveRight past = new EffectiveRight();
        past.setEmployeeId(EMPLOYEE);
        past.setRole("dev");
        past.setAccountType("standard");
        past.setAccount("acc-standard");
        past.setStartDate(d(1, 1));
        past.setEndDate(d(3, 31));
        new FakeRights().save(past);

        service.reconcile(EMPLOYEE);

        assertEquals(1, rightStore.size());
        assertTrue(submitted.isEmpty());
    }

    @Test
    void anExistingAccountOfTheTypeIsReusedAndLeftAlone() {
        Account existing = new Account();
        existing.setIdentifier("I000001");
        existing.setType("standard");
        existing.setIdentity(EMPLOYEE);
        existing.setSource(AccountSource.API);
        accountStore.put("I000001", existing);
        contract(1, d(1, 1), d(6, 30));

        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        verify(accountManager, never()).createAccount(any(), anyString(), anyString(), any(), any(AccountSchedule.class));
        assertEquals("I000001", right("dev").getAccount());

        service.removeAssignment(EMPLOYEE, assignment.getId());

        verify(accountManager, never()).deleteAccount(anyString());
        verify(accountManager, never()).updateSchedule(anyString(), any());
    }

    @Test
    void anExpiredAutomaticAccountIsReplacedByANewOne() {
        Account expired = new Account();
        expired.setIdentifier("acc-standard");
        expired.setType("standard");
        expired.setIdentity(EMPLOYEE);
        expired.setSource(AccountSource.ACTIVITY);
        expired.setStartDate(d(1, 1));
        expired.setEndDate(d(1, 31));
        accountStore.put("acc-standard", expired);
        contract(1, d(6, 1), null);

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        assertEquals(List.of("acc-standard"), deletedAccounts);
        verify(accountManager).createAccount(null, "standard", EMPLOYEE, null, plan(d(6, 1), null));
        assertEquals(d(6, 1), accountStore.get("acc-standard").getStartDate());
    }

    @Test
    void theAssignmentDatesOnlyNarrowTheContract() {
        contract(1, d(1, 1), d(12, 31));

        service.assignActivity(EMPLOYEE, 1L, "build", d(8, 1), d(9, 30));
        assertEquals(d(8, 1), right("dev").getStartDate());
        assertEquals(d(9, 30), right("dev").getEndDate());
        assertEquals(at(8, 1), orders(Action.ADD, DEV_TEAM).get(0).executeAt());

        // Dates en dehors du contrat : aucune période commune, aucun droit.
        service.assignActivity(EMPLOYEE, 1L, "ops-only", LocalDate.of(2027, 1, 1), null);
        assertEquals(1, rightStore.size());
    }

    @Test
    void aDirectRoleNeedsAReasonAndIsValidated() {
        contract(1, d(1, 1), null);

        Assignment assignment = service.assignRole(EMPLOYEE, 1L, " ops ", " admin ", " dépannage prod ", null, null);

        assertEquals(AssignmentSource.DIRECT, assignment.getSource());
        assertEquals("ops", assignment.getRole());
        assertEquals("dépannage prod", assignment.getReason());
        verify(validator).validate("ops", "admin");
        assertEquals("acc-admin", right("ops").getAccount());
        assertEquals(2, orders(Action.ADD, OPS_A).size() + orders(Action.ADD, OPS_B).size());
        assertThrows(InvalidAccountException.class,
                () -> service.assignRole(EMPLOYEE, 1L, "ops", "admin", "  ", null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.assignRole(EMPLOYEE, 1L, "ops", "admin", null, null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.assignRole(EMPLOYEE, 1L, "ops", "admin", "x".repeat(501), null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.assignRole(EMPLOYEE, 1L, null, "admin", "motif", null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.assignRole(EMPLOYEE, 1L, "ops", null, "motif", null, null));
    }

    @Test
    void aLeadTimeCreatesTheAccountEarlyWithItsRightsAndEnablesItLater() {
        // Compte créé 10 jours avant le contrat (rights donnés à ce moment), activé 3 jours avant.
        lifecycle("dev", new AccountLifecycle(10, 3, null, null));
        contract(1, d(7, 1), null);

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        verify(accountManager).createAccount(null, "standard", EMPLOYEE, null,
                new AccountSchedule(d(6, 21), d(6, 28), null, null));
        assertEquals(d(7, 1), right("dev").getStartDate());
        assertEquals(at(6, 21), orders(Action.ADD, DEV_TEAM).get(0).executeAt());
    }

    @Test
    void aGracePeriodDisablesThenDeletesTheAccountAfterTheEndOfTheRight() {
        lifecycle("dev", new AccountLifecycle(null, null, 5, 30));
        contract(1, d(1, 1), d(6, 30));

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        verify(accountManager).createAccount(null, "standard", EMPLOYEE, null,
                new AccountSchedule(d(1, 1), null, d(7, 5), d(7, 30)));
        // Les droits, eux, partent dès la fin du contrat.
        assertEquals(at(7, 1), orders(Action.REMOVE, DEV_TEAM).get(0).executeAt());
    }

    @Test
    void removingTheLastRoleOfAnAccountAppliesTheRoleGracePeriod() {
        lifecycle("dev", new AccountLifecycle(null, null, 10, 30));
        contract(1, d(1, 1), null);
        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        service.removeAssignment(EMPLOYEE, assignment.getId());

        verify(accountManager, never()).deleteAccount(anyString());
        verify(accountManager).updateSchedule("acc-standard", new AccountSchedule(d(1, 1), null, d(6, 24), d(7, 14)));
        assertEquals(d(7, 14), accountStore.get("acc-standard").getEndDate());
    }

    @Test
    void removingTheLastRoleWithoutDelayDeletesTheAccountAtOnce() {
        contract(1, d(1, 1), null);
        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        service.removeAssignment(EMPLOYEE, assignment.getId());

        verify(accountManager).deleteAccount("acc-standard");
    }

    @Test
    void aNewRoleDuringTheGracePeriodReusesAndReactivatesTheAccount() {
        lifecycle("dev", new AccountLifecycle(null, null, 10, 30));
        contract(1, d(1, 1), null);
        Assignment first = service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        service.removeAssignment(EMPLOYEE, first.getId());

        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        verify(accountManager, never()).deleteAccount(anyString());
        Account account = accountStore.get("acc-standard");
        assertNull(account.getEndDate());
        assertNull(account.getDisableDate());
    }

    @Test
    void rejectsInvalidAssignments() {
        contract(1, d(1, 1), null);
        Contract other = contract(2, d(1, 1), null);
        other.setEmployeeId("I000002");
        when(activities.findByName("absent")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.assignActivity("I999999", 1L, "build", null, null));
        assertThrows(NotFoundException.class, () -> service.assignActivity(EMPLOYEE, 9L, "build", null, null));
        assertThrows(NotFoundException.class, () -> service.assignActivity(EMPLOYEE, 2L, "build", null, null));
        assertThrows(NotFoundException.class, () -> service.assignActivity(EMPLOYEE, 1L, "absent", null, null));
        assertThrows(InvalidAccountException.class, () -> service.assignActivity(EMPLOYEE, 1L, " ", null, null));
        assertThrows(InvalidAccountException.class,
                () -> service.assignActivity(EMPLOYEE, 1L, "build", d(5, 1), d(4, 1)));
        assertTrue(assignmentStore.isEmpty());
    }

    @Test
    void anAssignmentThatCannotBeProvisionedIsNotKept() {
        contract(1, d(1, 1), null);
        when(accountManager.createAccount(any(), eq("standard"), eq(EMPLOYEE), any(), any(AccountSchedule.class)))
                .thenThrow(new InvalidAccountException("Type standard cannot generate an identifier"));

        assertThrows(InvalidAccountException.class, () -> service.assignActivity(EMPLOYEE, 1L, "build", null, null));

        assertTrue(assignmentStore.isEmpty());
        assertTrue(rightStore.isEmpty());
    }

    @Test
    void listsAssignmentsAndRightsOfAnExistingIdentityOnly() {
        contract(1, d(1, 1), null);
        service.assignActivity(EMPLOYEE, 1L, "build", null, null);

        assertEquals(1, service.getAssignments(EMPLOYEE).size());
        assertEquals(1, service.getRights(EMPLOYEE).size());
        assertThrows(NotFoundException.class, () -> service.getAssignments("I999999"));
        assertThrows(NotFoundException.class, () -> service.getRights("I999999"));
    }

    @Test
    void anAssignmentOfAnotherIdentityIsNotFound() {
        contract(1, d(1, 1), null);
        Assignment assignment = service.assignActivity(EMPLOYEE, 1L, "build", null, null);
        when(identities.existsByEmployeeId("I000002")).thenReturn(true);

        assertThrows(NotFoundException.class, () -> service.removeAssignment("I000002", assignment.getId()));
        assertThrows(NotFoundException.class,
                () -> service.updateAssignmentDates(EMPLOYEE, 999L, null, null));
    }

    @Test
    void releasingAnIdentityRemovesItsAssignmentsRightsAndAutomaticAccounts() {
        contract(1, d(1, 1), null);
        contract(2, d(9, 1), null);
        service.assignActivity(EMPLOYEE, 1L, "run", null, null);
        service.assignActivity(EMPLOYEE, 2L, "build", null, null);

        service.releaseAll(EMPLOYEE);

        assertTrue(assignmentStore.isEmpty());
        assertTrue(rightStore.isEmpty());
        assertEquals(1, orders(Action.REMOVE, OPS_A).size());
        assertEquals(1, orders(Action.REMOVE, DEV_TEAM).size());
        assertTrue(deletedAccounts.containsAll(List.of("acc-admin", "acc-standard")));
    }

    // --- Doublures en mémoire ---

    private class FakeAssignments implements AssignmentProvider {
        @Override
        public Assignment save(Assignment assignment) {
            if (assignment.getId() == null) {
                assignment.setId(++sequence);
            }
            assignmentStore.put(assignment.getId(), assignment);
            return assignment;
        }

        @Override
        public Optional<Assignment> findById(Long id) {
            return Optional.ofNullable(assignmentStore.get(id));
        }

        @Override
        public List<Assignment> findByEmployee(String employeeId) {
            return assignmentStore.values().stream().filter(a -> employeeId.equals(a.getEmployeeId()))
                    .sorted((a, b) -> a.getId().compareTo(b.getId())).toList();
        }

        @Override
        public List<Assignment> findByActivity(String activityName) {
            return assignmentStore.values().stream().filter(a -> activityName.equals(a.getActivity())).toList();
        }

        @Override
        public boolean existsByActivity(String activityName) {
            return !findByActivity(activityName).isEmpty();
        }

        @Override
        public boolean existsByRole(String roleName) {
            return assignmentStore.values().stream().anyMatch(a -> roleName.equals(a.getRole()));
        }

        @Override
        public void deleteById(Long id) {
            assignmentStore.remove(id);
        }
    }

    private class FakeRights implements EffectiveRightProvider {
        @Override
        public EffectiveRight save(EffectiveRight right) {
            if (right.getId() == null) {
                right.setId(++sequence);
            }
            rightStore.put(right.getId(), right);
            return right;
        }

        @Override
        public List<EffectiveRight> findByEmployee(String employeeId) {
            return rightStore.values().stream().filter(r -> employeeId.equals(r.getEmployeeId()))
                    .sorted((a, b) -> a.getId().compareTo(b.getId())).toList();
        }

        @Override
        public List<EffectiveRight> findAll() {
            return rightStore.values().stream().sorted((a, b) -> a.getId().compareTo(b.getId())).toList();
        }

        @Override
        public void deleteById(Long id) {
            rightStore.remove(id);
        }
    }

    private class FakeContracts implements ContractProvider {
        @Override
        public Contract save(Contract contract) {
            contractStore.put(contract.getId(), contract);
            return contract;
        }

        @Override
        public Optional<Contract> findById(Long id) {
            return Optional.ofNullable(contractStore.get(id));
        }

        @Override
        public Optional<Contract> findByReference(String source, String reference) {
            return contractStore.values().stream().filter(c -> reference.equals(c.getReference())).findFirst();
        }

        @Override
        public List<Contract> findAll(String employeeId, String typeName) {
            return contractStore.values().stream().filter(c -> employeeId.equals(c.getEmployeeId())).toList();
        }

        @Override
        public void deleteById(Long id) {
            contractStore.remove(id);
        }
    }

    private class FakeAccounts implements AccountProvider {
        @Override
        public Account save(Account account) {
            accountStore.put(account.getIdentifier(), account);
            return account;
        }

        @Override
        public Optional<Account> findByIdentifier(String identifier) {
            return Optional.ofNullable(accountStore.get(identifier));
        }

        @Override
        public boolean existsByIdentifier(String identifier) {
            return accountStore.containsKey(identifier);
        }

        @Override
        public List<Account> findAll(String employeeId, String typeName, boolean uncorrelatedOnly) {
            return new ArrayList<>(accountStore.values().stream()
                    .filter(a -> employeeId == null || employeeId.equals(a.getIdentity()))
                    .filter(a -> typeName == null || typeName.equals(a.getType())).toList());
        }

        @Override
        public void deleteByIdentifier(String identifier) {
            accountStore.remove(identifier);
        }
    }

    private class RecordingPublisher implements OrderPublisher {
        @Override
        public void submit(AccountOrder order) {
            throw new AssertionError("no account order expected: accounts go through the account manager");
        }

        @Override
        public void submit(AssignmentOrder order) {
            submitted.add(order);
        }

        @Override
        public void cancel(UUID orderId) {
            cancelled.add(orderId);
        }
    }
}
