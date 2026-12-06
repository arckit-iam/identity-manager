// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.exception.RequestConflictException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.Assignment;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.model.DriftKind;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.ValidationLevel;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.ActivityProvider;
import arckit.personmanager.domain.port.ContractProvider;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.RightRequestProvider;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.service.DriftManager;
import arckit.personmanager.domain.service.OrderSchedule;
import arckit.personmanager.domain.service.RequestManager.NewRequest;
import arckit.personmanager.domain.service.RightsManager;

class HexaRequestServiceTest {

    private static final Caller ADMIN = new Caller("root", Set.of(Caller.ADMIN));
    private static final Caller PUBLISHER = new Caller("pub", Set.of(Caller.PUBLISHER));
    private static final Caller BOSS = new Caller("boss", Set.of());
    private static final Caller OTHER = new Caller("other", Set.of());

    private RightRequestProvider requests;
    private ContractProvider contractProvider;
    private RoleProvider roles;
    private RightsManager rights;
    private DriftManager drifts;
    private ManagerScope scope;
    private AccountProvider accounts;
    private RoleDeliveryValidator validator;
    private HexaRequestService service;
    private Role role;

    @BeforeEach
    void setUp() {
        requests = mock(RightRequestProvider.class);
        roles = mock(RoleProvider.class);
        rights = mock(RightsManager.class);
        drifts = mock(DriftManager.class);
        scope = mock(ManagerScope.class);
        accounts = mock(AccountProvider.class);
        validator = mock(RoleDeliveryValidator.class);
        IdentityProvider identities = mock(IdentityProvider.class);
        ContractProvider contracts = mock(ContractProvider.class);
        contractProvider = contracts;
        service = new HexaRequestService(requests, roles, mock(ActivityProvider.class), contracts, identities,
                accounts, rights, drifts, validator, scope, mock(OrderSchedule.class));

        when(requests.save(any())).thenAnswer(call -> {
            RightRequest saved = call.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(1L);
            }
            return saved;
        });
        when(identities.existsByEmployeeId("I1")).thenReturn(true);
        Contract contract = new Contract();
        contract.setId(5L);
        contract.setEmployeeId("I1");
        when(contracts.findAll("I1", null)).thenReturn(List.of(contract));
        role = new Role();
        role.setName("compta");
        when(roles.findByName("compta")).thenReturn(Optional.of(role));
        when(validator.accountTypeFor(any(), any())).thenAnswer(call -> call.getArgument(1));
        Assignment assignment = new Assignment();
        assignment.setId(42L);
        when(rights.assignRole(any(), any(), any(), any(), any(), any(), any())).thenReturn(assignment);
        when(scope.manages(BOSS, "I1")).thenReturn(true);
        when(scope.profile(any())).thenReturn(new CallerProfile("x", null, List.of(), List.of()));
    }

    private static NewRequest command() {
        return new NewRequest("I1", null, null, "compta", null, "mission", null, null, null, null, null);
    }

    @Test
    void withSeveralContractsTheOneInForceCarriesTheRequest() {
        LocalDate today = LocalDate.now();
        when(contractProvider.findAll("I1", null)).thenReturn(List.of(
                contract(3L, "OLD", today.minusYears(2), today.minusYears(1)),
                contract(5L, "HR-5", today.minusMonths(1), null)));

        service.create(ADMIN, command());

        verify(rights).assignRole(eq("I1"), eq(5L), eq("compta"), any(), eq("mission"), any(), any());
    }

    @Test
    void withSeveralContractsInForceTheCallerMustChooseOne() {
        LocalDate today = LocalDate.now();
        Contract hr = contract(3L, "HR-3", today.minusYears(1), null);
        when(contractProvider.findAll("I1", null)).thenReturn(List.of(hr,
                contract(5L, "BUY-5", today.minusMonths(1), null)));
        when(contractProvider.findById(3L)).thenReturn(Optional.of(hr));

        InvalidAccountException error = assertThrows(InvalidAccountException.class,
                () -> service.create(ADMIN, command()));
        assertTrue(error.getMessage().contains("3 (HR-3)") && error.getMessage().contains("5 (BUY-5)"));

        service.create(ADMIN, new NewRequest("I1", 3L, null, "compta", null, "mission", null, null, null, null, null));
        verify(rights).assignRole(eq("I1"), eq(3L), eq("compta"), any(), eq("mission"), any(), any());
    }

    @Test
    void aPersonWithoutContractCannotReceiveARequest() {
        when(contractProvider.findAll("I1", null)).thenReturn(List.of());

        assertThrows(InvalidAccountException.class, () -> service.create(ADMIN, command()));
    }

    @Test
    void theContractsOfAPersonAreListedToThoseWhoMayRequestForHer() {
        assertEquals(1, service.contractsFor(BOSS, "I1").size());
        assertEquals(1, service.contractsFor(ADMIN, "I1").size());
        when(scope.profile(OTHER)).thenReturn(new CallerProfile("other", "I1", List.of(), List.of()));
        assertEquals(1, service.contractsFor(OTHER, "I1").size());
        assertThrows(NotAllowedException.class, () -> service.contractsFor(new Caller("stranger", Set.of()), "I1"));
        assertThrows(arckit.personmanager.domain.exception.NotFoundException.class,
                () -> service.contractsFor(ADMIN, "absent"));
    }

    private static Contract contract(Long id, String reference, LocalDate start, LocalDate end) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setEmployeeId("I1");
        contract.setReference(reference);
        contract.setStartDate(start);
        contract.setEndDate(end);
        return contract;
    }

    @Test
    void aRoleWithoutLevelIsGrantedAtOnce() {
        RightRequest request = service.create(ADMIN, command());

        assertEquals(RequestStatus.APPROVED, request.getStatus());
        assertEquals(42L, request.getAssignmentId());
        verify(rights).assignRole("I1", 5L, "compta", null, "mission", null, null);
    }

    @Test
    void aManagerRequestingValidatesTheTeamManagerLevelHimself() {
        role.setValidationLevels(List.of(ValidationLevel.TEAM_MANAGER));

        RightRequest request = service.create(BOSS, command());

        assertEquals(RequestStatus.APPROVED, request.getStatus());
        assertEquals(1, request.getDecisions().size());
    }

    @Test
    void anAdminLevelWaitsForAnAdminAndNobodyElseCanDecideIt() {
        role.setValidationLevels(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.ADMIN));
        RightRequest request = service.create(BOSS, command());
        when(requests.findById(1L)).thenReturn(Optional.of(request));

        assertEquals(RequestStatus.PENDING, request.getStatus());
        assertEquals(ValidationLevel.ADMIN, request.currentLevel());
        verify(rights, never()).assignRole(any(), any(), any(), any(), any(), any(), any());
        assertThrows(NotAllowedException.class, () -> service.approve(PUBLISHER, 1L, null));
        assertThrows(NotAllowedException.class, () -> service.approve(BOSS, 1L, null));

        RightRequest approved = service.approve(ADMIN, 1L, "ok");

        assertEquals(RequestStatus.APPROVED, approved.getStatus());
        assertEquals(42L, approved.getAssignmentId());
    }

    @Test
    void aPublisherCannotValidateHisOwnRequestButAnAdminCan() {
        role.setValidationLevels(List.of(ValidationLevel.PUBLISHER));
        RightRequest request = service.create(PUBLISHER, command());
        when(requests.findById(1L)).thenReturn(Optional.of(request));

        assertEquals(RequestStatus.PENDING, request.getStatus());
        assertThrows(NotAllowedException.class, () -> service.approve(PUBLISHER, 1L, null));
        assertEquals(RequestStatus.APPROVED, service.approve(ADMIN, 1L, null).getStatus());
    }

    @Test
    void rejectionNeedsACommentAndEndsTheRequest() {
        role.setValidationLevels(List.of(ValidationLevel.ADMIN));
        RightRequest request = service.create(PUBLISHER, command());
        when(requests.findById(1L)).thenReturn(Optional.of(request));

        assertThrows(InvalidAccountException.class, () -> service.reject(ADMIN, 1L, " "));
        assertEquals(RequestStatus.REJECTED, service.reject(ADMIN, 1L, "non").getStatus());
        assertThrows(RequestConflictException.class, () -> service.approve(ADMIN, 1L, null));
        verify(rights, never()).assignRole(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void onlyTheAuthorOrAnAdminCancels() {
        role.setValidationLevels(List.of(ValidationLevel.ADMIN));
        RightRequest request = service.create(PUBLISHER, command());
        when(requests.findById(1L)).thenReturn(Optional.of(request));

        assertThrows(NotAllowedException.class, () -> service.cancel(OTHER, 1L));
        assertEquals(RequestStatus.CANCELLED, service.cancel(PUBLISHER, 1L).getStatus());
    }

    @Test
    void aCallerOutsideTheTeamsCannotRequestAndAReasonIsRequired() {
        assertThrows(NotAllowedException.class, () -> service.create(OTHER, command()));
        assertThrows(InvalidAccountException.class, () -> service.create(ADMIN,
                new NewRequest("I1", null, null, "compta", null, " ", null, null, null, null, null)));
        assertThrows(InvalidAccountException.class, () -> service.create(ADMIN,
                new NewRequest("I1", null, "act", "compta", null, "x", null, null, null, null, null)));
        verify(requests, never()).save(any());
    }

    @Test
    void aManagerSeesTheRequestsOfHisPeopleAndHisOwnOnly() {
        RightRequest mine = new RightRequest();
        mine.setRequestedBy("boss");
        mine.setEmployeeId("I9");
        RightRequest hers = new RightRequest();
        hers.setRequestedBy("pub");
        hers.setEmployeeId("I1");
        RightRequest foreign = new RightRequest();
        foreign.setRequestedBy("pub");
        foreign.setEmployeeId("I7");
        when(requests.findAll(null)).thenReturn(List.of(mine, hers, foreign));
        when(scope.profile(BOSS)).thenReturn(new CallerProfile("boss", "B1", List.of("T"), List.of("I1")));

        assertEquals(List.of(mine, hers), service.getRequests(BOSS, null));
        assertEquals(3, service.getRequests(PUBLISHER, null).size());
    }

    private Drift drift() {
        return new Drift(DriftKind.UNJUSTIFIED_MEMBERSHIP, "ldap://L", "compta-lecture", "uid=alice", "alice", "I1",
                List.of("compta"), "external", OffsetDateTime.now());
    }

    @Test
    void aPersonRequestingForHimselfWaitsForHisManagerEvenWithoutLevel() {
        when(scope.profile(OTHER)).thenReturn(new CallerProfile("other", "I1", List.of(), List.of()));

        RightRequest request = service.create(OTHER, command());
        when(requests.findById(1L)).thenReturn(Optional.of(request));

        assertEquals(RequestStatus.PENDING, request.getStatus());
        assertEquals(List.of(ValidationLevel.TEAM_MANAGER), request.getLevels());
        verify(rights, never()).assignRole(any(), any(), any(), any(), any(), any(), any());
        assertThrows(NotAllowedException.class, () -> service.approve(OTHER, 1L, null));
        assertEquals(RequestStatus.APPROVED, service.approve(BOSS, 1L, "ok").getStatus());
    }

    @Test
    void aPersonSeesTheRequestsMadeForHim() {
        RightRequest forMe = new RightRequest();
        forMe.setRequestedBy("boss");
        forMe.setEmployeeId("I1");
        RightRequest foreign = new RightRequest();
        foreign.setRequestedBy("boss");
        foreign.setEmployeeId("I7");
        when(requests.findAll(null)).thenReturn(List.of(forMe, foreign));
        when(scope.profile(OTHER)).thenReturn(new CallerProfile("other", "I1", List.of(), List.of()));

        assertEquals(List.of(forMe), service.getRequests(OTHER, null));
    }

    @Test
    void aPublisherRegularizesByHandADriftThatBelongsToNobody() {
        Drift orphan = new Drift(DriftKind.UNJUSTIFIED_MEMBERSHIP, "ldap://L", "compta-lecture", "uid=mallory", null,
                null, List.of("compta"), "external", OffsetDateTime.now());
        when(drifts.getDrifts()).thenReturn(List.of(orphan));
        NewRequest command = new NewRequest("I1", null, null, "compta", "standard", "regularisation", null, null,
                "ldap://L", "compta-lecture", "uid=mallory");

        RightRequest request = service.create(PUBLISHER, command);

        assertEquals(RequestStatus.APPROVED, request.getStatus());
        assertEquals("uid=mallory", request.getDriftMember());
        verify(rights).assignRole(eq("I1"), anyLong(), eq("compta"), eq("standard"), any(), any(), any());
        assertThrows(NotAllowedException.class, () -> service.create(BOSS, command));
    }

    @Test
    void theCatalogueShowsRolesWithTheirLevelsAndTypesButNotTheirGroups() {
        role.setDescription("Comptabilite");
        role.setValidationLevels(List.of(ValidationLevel.ADMIN));
        when(roles.findAll()).thenReturn(List.of(role));
        when(validator.deliverableTypes(role)).thenReturn(List.of("standard"));

        var catalog = service.requestables();

        assertEquals(1, catalog.size());
        assertEquals("ROLE", catalog.get(0).kind());
        assertEquals("compta", catalog.get(0).name());
        assertEquals(List.of("standard"), catalog.get(0).accountTypes());
        assertEquals(List.of(ValidationLevel.ADMIN), catalog.get(0).validationLevels());
    }

    @Test
    void regularizesADriftThroughOneOfItsRoles() {
        when(drifts.getDrifts()).thenReturn(List.of(drift()));
        Account alice = new Account();
        alice.setIdentifier("alice");
        alice.setType("standard");
        when(accounts.findByIdentifier("alice")).thenReturn(Optional.of(alice));
        NewRequest command = new NewRequest("I1", null, null, "compta", null, "regularisation", null, null,
                "ldap://L", "compta-lecture", "uid=alice");

        RightRequest request = service.create(BOSS, command);

        assertEquals("standard", request.getAccountType());
        assertEquals("uid=alice", request.getDriftMember());
        verify(rights).assignRole(eq("I1"), anyLong(), eq("compta"), eq("standard"), any(), any(), any());
    }

    @Test
    void refusesADriftThatDoesNotConcernThePersonOrAnotherRoleOrIsAlreadyBeingRegularized() {
        when(drifts.getDrifts()).thenReturn(List.of(drift()));
        Role other = new Role();
        other.setName("rh");
        when(roles.findByName("rh")).thenReturn(Optional.of(other));

        assertThrows(InvalidAccountException.class, () -> service.create(BOSS, new NewRequest("I1", null, null, "rh",
                null, "x", null, null, "ldap://L", "compta-lecture", "uid=alice")));
        when(requests.findPendingByDrift("ldap://L", "compta-lecture", "uid=alice"))
                .thenReturn(Optional.of(new RightRequest()));
        assertThrows(RequestConflictException.class, () -> service.create(BOSS, new NewRequest("I1", null, null,
                "compta", null, "x", null, null, "ldap://L", "compta-lecture", "uid=alice")));
        assertTrue(service.findPendingForDrift("ldap://L", "compta-lecture", "uid=alice").isPresent());
    }
}
