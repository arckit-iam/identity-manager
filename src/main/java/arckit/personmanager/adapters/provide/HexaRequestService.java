// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.exception.RequestConflictException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.Activity;
import arckit.personmanager.domain.model.ActivityLine;
import arckit.personmanager.domain.model.Assignment;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.model.DriftKind;
import arckit.personmanager.domain.model.RequestDecision;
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
import arckit.personmanager.domain.service.RequestManager;
import arckit.personmanager.domain.service.RightsManager;

@Service
public class HexaRequestService implements RequestManager {

    private static final int MAX_TEXT = 500;

    private final RightRequestProvider requests;
    private final RoleProvider roleProvider;
    private final ActivityProvider activityProvider;
    private final ContractProvider contractProvider;
    private final IdentityProvider identityProvider;
    private final AccountProvider accountProvider;
    private final RightsManager rightsManager;
    private final DriftManager driftManager;
    private final RoleDeliveryValidator validator;
    private final ManagerScope scope;
    private final OrderSchedule schedule;

    @Autowired
    HexaRequestService(RightRequestProvider requests, RoleProvider roleProvider, ActivityProvider activityProvider,
            ContractProvider contractProvider, IdentityProvider identityProvider, AccountProvider accountProvider,
            RightsManager rightsManager, DriftManager driftManager, RoleDeliveryValidator validator,
            ManagerScope scope, OrderSchedule schedule) {
        this.requests = requests;
        this.roleProvider = roleProvider;
        this.activityProvider = activityProvider;
        this.contractProvider = contractProvider;
        this.identityProvider = identityProvider;
        this.accountProvider = accountProvider;
        this.rightsManager = rightsManager;
        this.driftManager = driftManager;
        this.validator = validator;
        this.scope = scope;
        this.schedule = schedule;
    }

    @Override
    public CallerProfile profile(Caller caller) {
        return scope.profile(caller);
    }

    @Override
    public List<RightRequest> getRequests(Caller caller, RequestStatus status) {
        List<RightRequest> all = requests.findAll(status);
        if (caller.isPublisher()) {
            return all;
        }
        CallerProfile profile = scope.profile(caller);
        return all.stream().filter(r -> caller.username().equals(r.getRequestedBy())
                || r.getEmployeeId() != null && r.getEmployeeId().equals(profile.employeeId())
                || profile.managedPeople().contains(r.getEmployeeId())).toList();
    }

    @Override
    public List<Requestable> requestables() {
        List<Requestable> catalog = new ArrayList<>();
        for (Role role : roleProvider.findAll()) {
            catalog.add(new Requestable("ROLE", role.getName(), role.getDescription(),
                    role.getScope() == null ? null : role.getScope().name(), role.getAccountType(),
                    validator.deliverableTypes(role), List.copyOf(role.getValidationLevels())));
        }
        for (Activity activity : activityProvider.findAll()) {
            catalog.add(new Requestable("ACTIVITY", activity.getName(), activity.getDescription(), null, null,
                    List.of(), activityLevels(activity)));
        }
        return catalog;
    }

    @Override
    public RightRequest getRequest(Caller caller, Long id) {
        RightRequest request = find(id);
        if (!canSee(caller, request)) {
            throw new NotAllowedException("This request is outside your scope: " + id);
        }
        return request;
    }

    @Override
    public RightRequest create(Caller caller, NewRequest command) {
        String employeeId = command.employeeId();
        if (employeeId == null || employeeId.isBlank() || !identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The person does not exist: " + employeeId);
        }
        boolean self = employeeId.equals(scope.profile(caller).employeeId());
        boolean manager = !self && scope.manages(caller, employeeId);
        if (!caller.isPublisher() && !self && !manager) {
            throw new NotAllowedException(
                    "You can only make requests for yourself or for the people of the teams you manage");
        }
        String reason = text(command.reason());
        if (reason == null) {
            throw new InvalidAccountException("A reason is required");
        }
        boolean hasRole = command.role() != null && !command.role().isBlank();
        boolean hasActivity = command.activity() != null && !command.activity().isBlank();
        if (hasRole == hasActivity) {
            throw new InvalidAccountException("Request either a role or an activity");
        }
        if (command.startDate() != null && command.endDate() != null && command.endDate().isBefore(command.startDate())) {
            throw new InvalidAccountException("The end date cannot be before the start date");
        }
        RightRequest request = new RightRequest();
        Drift drift = command.driftSystem() == null ? null : findDrift(caller, command, employeeId);
        request.setEmployeeId(employeeId);
        request.setContractId(contract(employeeId, command.contractId()));
        request.setReason(reason);
        request.setStartDate(command.startDate());
        request.setEndDate(command.endDate());
        request.setRequestedBy(caller.username());
        request.setCreatedAt(OffsetDateTime.now());
        if (hasRole) {
            String roleName = command.role().trim();
            Role role = roleProvider.findByName(roleName)
                    .orElseThrow(() -> new NotFoundException("The role does not exist: " + roleName));
            String type = validator.accountTypeFor(roleName, accountTypeOf(command, drift));
            validator.validate(roleName, type);
            request.setRole(roleName);
            request.setAccountType(type);
            request.setLevels(new ArrayList<>(role.getValidationLevels()));
        } else {
            Activity activity = activityProvider.findByName(command.activity().trim())
                    .orElseThrow(() -> new NotFoundException("The activity does not exist: " + command.activity()));
            request.setActivity(activity.getName());
            request.setLevels(new ArrayList<>(activityLevels(activity)));
        }
        // Quelqu'un qui demande pour lui-même passe d'abord par son responsable, même si le rôle ne prévoit rien.
        if (self && !caller.isPublisher()
                && (request.getLevels().isEmpty() || request.getLevels().get(0) != ValidationLevel.TEAM_MANAGER)) {
            request.getLevels().add(0, ValidationLevel.TEAM_MANAGER);
        }
        if (drift != null) {
            if (request.getRole() == null || drift.roles().stream().noneMatch(r -> r.equals(request.getRole()))) {
                throw new InvalidAccountException("Request one of the roles that give this group: " + drift.roles());
            }
            if (requests.findPendingByDrift(drift.system(), drift.entitlement(), drift.member()).isPresent()) {
                throw new RequestConflictException("A request already regularizes this drift");
            }
            request.setDriftSystem(drift.system());
            request.setDriftEntitlement(drift.entitlement());
            request.setDriftMember(drift.member());
        }
        // Un responsable qui demande valide d'emblée le niveau qui le désigne.
        RequestDecision auto = null;
        if (manager && !request.getLevels().isEmpty() && request.getLevels().get(0) == ValidationLevel.TEAM_MANAGER) {
            auto = new RequestDecision(ValidationLevel.TEAM_MANAGER, caller.username(), true,
                    "Demande faite par le responsable", OffsetDateTime.now());
        }
        if (auto != null) {
            request.getDecisions().add(auto);
            request.setLevelIndex(1);
        }
        return finishIfComplete(request);
    }

    @Override
    public RightRequest approve(Caller caller, Long id, String comment) {
        RightRequest request = pending(id);
        ValidationLevel level = authorize(caller, request);
        request.getDecisions().add(new RequestDecision(level, caller.username(), true, text(comment), OffsetDateTime.now()));
        request.setLevelIndex(request.getLevelIndex() + 1);
        return finishIfComplete(request);
    }

    @Override
    public RightRequest reject(Caller caller, Long id, String comment) {
        RightRequest request = pending(id);
        ValidationLevel level = authorize(caller, request);
        String text = text(comment);
        if (text == null) {
            throw new InvalidAccountException("A comment is required to reject a request");
        }
        request.getDecisions().add(new RequestDecision(level, caller.username(), false, text, OffsetDateTime.now()));
        request.setStatus(RequestStatus.REJECTED);
        request.setDecidedAt(OffsetDateTime.now());
        return requests.save(request);
    }

    @Override
    public RightRequest cancel(Caller caller, Long id) {
        RightRequest request = pending(id);
        if (!caller.isAdmin() && !caller.username().equals(request.getRequestedBy())) {
            throw new NotAllowedException("Only the author of a request or an administrator can cancel it");
        }
        request.setStatus(RequestStatus.CANCELLED);
        request.setDecidedAt(OffsetDateTime.now());
        return requests.save(request);
    }

    @Override
    public Optional<RightRequest> findPendingForDrift(String system, String entitlement, String member) {
        return requests.findPendingByDrift(system, entitlement, member);
    }

    /** Dernier niveau franchi (ou aucun niveau) : crée l'assignation, puis enregistre la demande comme acceptée. */
    private RightRequest finishIfComplete(RightRequest request) {
        if (request.getLevelIndex() < request.getLevels().size()) {
            return requests.save(request);
        }
        Assignment assignment = request.getRole() != null
                ? rightsManager.assignRole(request.getEmployeeId(), request.getContractId(), request.getRole(),
                        request.getAccountType(), request.getReason(), request.getStartDate(), request.getEndDate())
                : rightsManager.assignActivity(request.getEmployeeId(), request.getContractId(),
                        request.getActivity(), request.getStartDate(), request.getEndDate());
        request.setAssignmentId(assignment.getId());
        request.setStatus(RequestStatus.APPROVED);
        request.setDecidedAt(OffsetDateTime.now());
        return requests.save(request);
    }

    /** Niveau en attente que l'appelant a le droit de décider. */
    private ValidationLevel authorize(Caller caller, RightRequest request) {
        ValidationLevel level = request.currentLevel();
        boolean allowed = switch (level) {
            case ADMIN -> caller.isAdmin();
            case PUBLISHER -> caller.isPublisher();
            case TEAM_MANAGER -> caller.isPublisher() || scope.manages(caller, request.getEmployeeId());
        };
        if (!allowed) {
            throw new NotAllowedException("This request awaits the validation of: " + level);
        }
        if (!caller.isAdmin() && caller.username().equals(request.getRequestedBy())) {
            throw new NotAllowedException("You cannot validate your own request");
        }
        return level;
    }

    private boolean canSee(Caller caller, RightRequest request) {
        return caller.isPublisher() || caller.username().equals(request.getRequestedBy())
                || request.getEmployeeId() != null && request.getEmployeeId().equals(scope.profile(caller).employeeId())
                || scope.manages(caller, request.getEmployeeId());
    }

    private List<ValidationLevel> activityLevels(Activity activity) {
        return ValidationLevel.union(activity.getLines().stream()
                .map(ActivityLine::role).distinct()
                .map(name -> roleProvider.findByName(name).map(Role::getValidationLevels).orElse(List.<ValidationLevel>of()))
                .toList());
    }

    private RightRequest find(Long id) {
        return requests.findById(id).orElseThrow(() -> new NotFoundException("The request does not exist: " + id));
    }

    private RightRequest pending(Long id) {
        RightRequest request = find(id);
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new RequestConflictException("The request is already " + request.getStatus().name().toLowerCase(Locale.ROOT));
        }
        return request;
    }

    private Long contract(String employeeId, Long contractId) {
        if (contractId != null) {
            Contract contract = contractProvider.findById(contractId).filter(c -> employeeId.equals(c.getEmployeeId()))
                    .orElseThrow(() -> new NotFoundException("The contract does not exist: " + contractId));
            return contract.getId();
        }
        List<Contract> contracts = contractProvider.findAll(employeeId, null);
        if (contracts.size() == 1) {
            return contracts.get(0).getId();
        }
        // Plusieurs contrats : celui qui est en cours aujourd'hui, s'il est seul ; sinon c'est à l'appelant de choisir.
        LocalDate today = LocalDate.now();
        List<Contract> current = contracts.stream()
                .filter(c -> !c.getStartDate().isAfter(today) && (c.getEndDate() == null || !c.getEndDate().isBefore(today)))
                .toList();
        if (current.size() == 1) {
            return current.get(0).getId();
        }
        if (contracts.isEmpty()) {
            throw new InvalidAccountException("The person has no contract");
        }
        throw new InvalidAccountException("The person has several contracts, choose one with contractId: "
                + (current.isEmpty() ? contracts : current).stream()
                        .map(c -> c.getId() + " (" + c.getReference() + ")").collect(Collectors.joining(", ")));
    }

    @Override
    public List<Contract> contractsFor(Caller caller, String employeeId) {
        if (employeeId == null || employeeId.isBlank() || !identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The person does not exist: " + employeeId);
        }
        boolean self = employeeId.equals(scope.profile(caller).employeeId());
        if (!caller.isPublisher() && !self && !scope.manages(caller, employeeId)) {
            throw new NotAllowedException(
                    "You can only see the contracts of yourself or of the people of the teams you manage");
        }
        return contractProvider.findAll(employeeId, null);
    }

    /**
     * L'écart existe encore et concerne cette personne. Quand l'écart n'est rattaché à personne, seul un
     * publicateur ou un administrateur peut le régulariser à la main en désignant la personne.
     */
    private Drift findDrift(Caller caller, NewRequest command, String employeeId) {
        Drift drift = driftManager.getDrifts().stream()
                .filter(d -> d.kind() == DriftKind.UNJUSTIFIED_MEMBERSHIP && same(d.system(), command.driftSystem())
                        && same(d.entitlement(), command.driftEntitlement()) && same(d.member(), command.driftMember()))
                .findFirst().orElseThrow(() -> new NotFoundException("The drift no longer exists"));
        if (drift.employeeId() == null) {
            if (!caller.isPublisher()) {
                throw new NotAllowedException("Only a publisher or an administrator can regularize a drift that"
                        + " belongs to nobody");
            }
        } else if (!drift.employeeId().equals(employeeId)) {
            throw new InvalidAccountException("The drift does not concern this person");
        }
        return drift;
    }

    /** Type de compte demandé, sinon celui du compte écarté pour une régularisation. */
    private String accountTypeOf(NewRequest command, Drift drift) {
        if (command.accountType() != null && !command.accountType().isBlank()) {
            return command.accountType();
        }
        if (drift == null || drift.account() == null) {
            return null;
        }
        return accountProvider.findByIdentifier(drift.account()).map(Account::getType).orElse(null);
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && a.equalsIgnoreCase(b);
    }

    private static String text(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.trim().length() > MAX_TEXT) {
            throw new InvalidAccountException("A text is limited to " + MAX_TEXT + " characters");
        }
        return value.trim();
    }
}
