// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Account;
import arckit.identitymanager.domain.model.AccountLifecycle;
import arckit.identitymanager.domain.model.AccountSchedule;
import arckit.identitymanager.domain.model.AccountSource;
import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.model.AssignmentOrder;
import arckit.identitymanager.domain.model.AssignmentSource;
import arckit.identitymanager.domain.model.Contract;
import arckit.identitymanager.domain.model.EffectiveRight;
import arckit.identitymanager.domain.model.EntitlementRef;
import arckit.identitymanager.domain.model.Period;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.port.AccountProvider;
import arckit.identitymanager.domain.port.ActivityProvider;
import arckit.identitymanager.domain.port.AssignmentProvider;
import arckit.identitymanager.domain.port.ContractProvider;
import arckit.identitymanager.domain.port.EffectiveRightProvider;
import arckit.identitymanager.domain.port.IdentityProvider;
import arckit.identitymanager.domain.port.OrderPublisher;
import arckit.identitymanager.domain.port.RoleProvider;
import arckit.identitymanager.domain.service.AccountManager;
import arckit.identitymanager.domain.service.OrderSchedule;
import arckit.identitymanager.domain.service.RightsManager;

/**
 * Calcule les droits d'une identité sur la frise de ses contrats.
 *
 * <p>Les droits souhaités sont, pour chaque couple (rôle, type de compte), l'union des périodes des assignations
 * (période du contrat resserrée par les dates de l'assignation) : deux contrats qui se chevauchent ou se suivent
 * cumulent leurs droits sans rupture, des contrats successifs retirent les droits du premier à sa fin puis donnent
 * ceux du suivant. Ils sont comparés aux droits effectifs déjà enregistrés et seule la différence génère des ordres.
 */
@Service
public class HexaRightsService implements RightsManager {

    private final AssignmentProvider assignmentProvider;
    private final EffectiveRightProvider rightProvider;
    private final ActivityProvider activityProvider;
    private final RoleProvider roleProvider;
    private final ContractProvider contractProvider;
    private final IdentityProvider identityProvider;
    private final AccountProvider accountProvider;
    private final AccountManager accountManager;
    private final RoleDeliveryValidator validator;
    private final OrderPublisher orderPublisher;
    private final OrderSchedule schedule;

    @Autowired
    HexaRightsService(AssignmentProvider assignmentProvider, EffectiveRightProvider rightProvider,
            ActivityProvider activityProvider, RoleProvider roleProvider, ContractProvider contractProvider,
            IdentityProvider identityProvider, AccountProvider accountProvider, AccountManager accountManager,
            RoleDeliveryValidator validator, OrderPublisher orderPublisher, OrderSchedule schedule) {
        this.assignmentProvider = assignmentProvider;
        this.rightProvider = rightProvider;
        this.activityProvider = activityProvider;
        this.roleProvider = roleProvider;
        this.contractProvider = contractProvider;
        this.identityProvider = identityProvider;
        this.accountProvider = accountProvider;
        this.accountManager = accountManager;
        this.validator = validator;
        this.orderPublisher = orderPublisher;
        this.schedule = schedule;
    }

    private record RightKey(String role, String accountType) {
    }

    @Override
    public List<Assignment> getAssignments(String employeeId) {
        requireIdentity(employeeId);
        return assignmentProvider.findByEmployee(employeeId);
    }

    @Override
    public List<EffectiveRight> getRights(String employeeId) {
        requireIdentity(employeeId);
        return rightProvider.findByEmployee(employeeId);
    }

    @Override
    public Assignment assignActivity(String employeeId, Long contractId, String activityName, LocalDate startDate,
            LocalDate endDate) {
        requireContract(employeeId, contractId);
        validateDates(startDate, endDate);
        if (activityName == null || activityName.isBlank()) {
            throw new InvalidAccountException("The activity is required");
        }
        Activity activity = activityProvider.findByName(activityName.trim())
                .orElseThrow(() -> new NotFoundException("The activity does not exist: " + activityName));
        Assignment assignment = newAssignment(employeeId, contractId, AssignmentSource.ACTIVITY, startDate, endDate);
        assignment.setActivity(activity.getName());
        return saveAndReconcile(assignment);
    }

    @Override
    public Assignment assignRole(String employeeId, Long contractId, String roleName, String accountType,
            String reason, LocalDate startDate, LocalDate endDate) {
        requireContract(employeeId, contractId);
        validateDates(startDate, endDate);
        if (reason == null || reason.isBlank()) {
            throw new InvalidAccountException("A reason is required to assign a role directly");
        }
        if (reason.trim().length() > 500) {
            throw new InvalidAccountException("The reason is limited to 500 characters");
        }
        if (roleName == null || roleName.isBlank()) {
            throw new InvalidAccountException("A role is required");
        }
        String type = validator.accountTypeFor(roleName.trim(), accountType);
        validator.validate(roleName.trim(), type);
        Assignment assignment = newAssignment(employeeId, contractId, AssignmentSource.DIRECT, startDate, endDate);
        assignment.setRole(roleName.trim());
        assignment.setAccountType(type);
        assignment.setReason(reason.trim());
        return saveAndReconcile(assignment);
    }

    @Override
    public Assignment updateAssignmentDates(String employeeId, Long assignmentId, LocalDate startDate,
            LocalDate endDate) {
        Assignment assignment = findAssignment(employeeId, assignmentId);
        validateDates(startDate, endDate);
        assignment.setStartDate(startDate);
        assignment.setEndDate(endDate);
        return saveAndReconcile(assignment);
    }

    @Override
    public void removeAssignment(String employeeId, Long assignmentId) {
        findAssignment(employeeId, assignmentId);
        assignmentProvider.deleteById(assignmentId);
        reconcile(employeeId);
    }

    @Override
    public void releaseAll(String employeeId) {
        assignmentProvider.findByEmployee(employeeId).forEach(a -> assignmentProvider.deleteById(a.getId()));
        reconcile(employeeId);
    }

    @Override
    public void reconcile(String employeeId) {
        LocalDate today = schedule.today();
        Map<RightKey, List<Period>> desired = desiredRights(employeeId, today);
        Map<String, String> accounts = ensureAccounts(employeeId, desired);

        Map<RightKey, List<EffectiveRight>> existing = new LinkedHashMap<>();
        rightProvider.findByEmployee(employeeId).stream().filter(r -> !schedule.hasEnded(r.getEndDate()))
                .forEach(r -> existing.computeIfAbsent(new RightKey(r.getRole(), r.getAccountType()),
                        k -> new ArrayList<>()).add(r));
        desired.keySet().forEach(key -> existing.putIfAbsent(key, new ArrayList<>()));
        Map<String, List<AccountLifecycle>> revoked = new HashMap<>();

        existing.forEach((key, rights) -> {
            List<EffectiveRight> remaining = new ArrayList<>(rights);
            remaining.sort(Comparator.comparing(EffectiveRight::getStartDate));
            for (Period period : desired.getOrDefault(key, List.of())) {
                Optional<EffectiveRight> match = match(remaining, period, today);
                if (match.isPresent()) {
                    remaining.remove(match.get());
                    align(match.get(), period);
                } else {
                    grant(employeeId, key, period, accounts.get(key.accountType()));
                }
            }
            remaining.forEach(right -> {
                revoked.computeIfAbsent(right.getAccountType(), k -> new ArrayList<>())
                        .add(lifecycleOf(right.getRole()));
                revoke(right);
            });
        });

        accountProvider.findAll(employeeId, null, false).stream()
                .filter(a -> a.getSource() == AccountSource.ACTIVITY && !accounts.containsKey(a.getType()))
                .forEach(a -> retire(a, revoked.get(a.getType()), today));
    }

    /**
     * Fin de vie d'un compte automatique dont plus aucun droit n'a de raison d'être : supprimé tout de suite sans
     * délai, sinon désactivé puis supprimé selon le plus long délai des rôles retirés. Une fin déjà planifiée (droits
     * arrivés à terme) n'est pas modifiée.
     */
    private void retire(Account account, List<AccountLifecycle> revokedRoles, LocalDate today) {
        boolean pendingEnable = account.getEnableDate() != null && !schedule.hasStarted(account.getEnableDate());
        if (!schedule.hasStarted(account.getStartDate()) || pendingEnable || schedule.hasEnded(account.getEndDate())) {
            accountManager.deleteAccount(account.getIdentifier());
            return;
        }
        if (revokedRoles == null || revokedRoles.isEmpty()) {
            if (account.getEndDate() == null) {
                accountManager.deleteAccount(account.getIdentifier());
            }
            return;
        }
        int delete = revokedRoles.stream().mapToInt(AccountLifecycle::delete).max().orElse(0);
        int disable = revokedRoles.stream().mapToInt(AccountLifecycle::disable).max().orElse(0);
        if (delete == 0) {
            accountManager.deleteAccount(account.getIdentifier());
            return;
        }
        LocalDate end = today.plusDays(delete - 1L);
        if (account.getEndDate() != null && !account.getEndDate().isAfter(end)) {
            return;
        }
        LocalDate disableDate = disable < delete ? today.plusDays(disable - 1L) : null;
        accountManager.updateSchedule(account.getIdentifier(),
                new AccountSchedule(account.getStartDate(), null, disableDate, end).normalized(today));
    }

    private AccountLifecycle lifecycleOf(String roleName) {
        return roleProvider.findByName(roleName).map(Role::getLifecycle).orElse(AccountLifecycle.DEFAULT);
    }

    private Assignment newAssignment(String employeeId, Long contractId, AssignmentSource source, LocalDate startDate,
            LocalDate endDate) {
        Assignment assignment = new Assignment();
        assignment.setEmployeeId(employeeId);
        assignment.setContractId(contractId);
        assignment.setSource(source);
        assignment.setStartDate(startDate);
        assignment.setEndDate(endDate);
        assignment.setCreatedAt(OffsetDateTime.now());
        return assignment;
    }

    private Assignment saveAndReconcile(Assignment assignment) {
        boolean isNew = assignment.getId() == null;
        Assignment saved = assignmentProvider.save(assignment);
        try {
            reconcile(saved.getEmployeeId());
        } catch (RuntimeException e) {
            if (isNew) {
                assignmentProvider.deleteById(saved.getId());
            }
            throw e;
        }
        return saved;
    }

    /** Droits souhaités à partir des contrats et assignations, périodes fusionnées et sans les périodes révolues. */
    private Map<RightKey, List<Period>> desiredRights(String employeeId, LocalDate today) {
        Map<Long, Contract> contracts = new HashMap<>();
        contractProvider.findAll(employeeId, null).forEach(c -> contracts.put(c.getId(), c));
        Map<RightKey, List<Period>> raw = new LinkedHashMap<>();
        for (Assignment assignment : assignmentProvider.findByEmployee(employeeId)) {
            Contract contract = contracts.get(assignment.getContractId());
            if (contract == null) {
                continue;
            }
            Optional<Period> period = new Period(contract.getStartDate(), contract.getEndDate())
                    .intersect(new Period(assignment.getStartDate(), assignment.getEndDate()));
            if (period.isEmpty() || period.get().endedBefore(today)) {
                continue;
            }
            for (ActivityLine line : lines(assignment)) {
                raw.computeIfAbsent(new RightKey(line.role(), line.accountType()), k -> new ArrayList<>())
                        .add(period.get());
            }
        }
        Map<RightKey, List<Period>> merged = new LinkedHashMap<>();
        raw.forEach((key, periods) -> merged.put(key, Period.merge(periods)));
        return merged;
    }

    private List<ActivityLine> lines(Assignment assignment) {
        if (assignment.getSource() == AssignmentSource.DIRECT) {
            return List.of(new ActivityLine(assignment.getRole(), assignment.getAccountType()));
        }
        return activityProvider.findByName(assignment.getActivity()).map(Activity::getLines).orElse(List.of());
    }

    /**
     * Garantit, pour chaque type de compte nécessaire, un compte de l'identité : celui qui existe déjà, sinon un compte créé
     * automatiquement (source ACTIVITY) dont la validité couvre les périodes. Retourne l'identifiant du compte par type.
     */
    private Map<String, String> ensureAccounts(String employeeId, Map<RightKey, List<Period>> desired) {
        record Span(Period period, AccountLifecycle lifecycle) {
        }
        Map<String, List<Span>> byType = new LinkedHashMap<>();
        desired.forEach((key, periods) -> {
            AccountLifecycle lifecycle = lifecycleOf(key.role());
            periods.forEach(p -> byType.computeIfAbsent(key.accountType(), k -> new ArrayList<>())
                    .add(new Span(p, lifecycle)));
        });
        LocalDate today = schedule.today();
        Map<String, String> accounts = new HashMap<>();
        byType.forEach((type, spans) -> {
            // Création et activation au plus tôt demandé par un rôle ; fin de vie au plus tard demandé par un rôle.
            LocalDate start = spans.stream().map(s -> s.period().start().minusDays(s.lifecycle().create()))
                    .min(LocalDate::compareTo).orElseThrow();
            LocalDate enable = spans.stream().map(s -> s.period().start().minusDays(s.lifecycle().enable()))
                    .min(LocalDate::compareTo).orElseThrow();
            boolean open = spans.stream().anyMatch(s -> s.period().end() == null);
            LocalDate end = open ? null : spans.stream()
                    .map(s -> s.period().end().plusDays(s.lifecycle().delete())).max(LocalDate::compareTo)
                    .orElseThrow();
            LocalDate disable = open ? null : spans.stream()
                    .map(s -> s.period().end().plusDays(s.lifecycle().disable())).max(LocalDate::compareTo)
                    .orElseThrow();
            // Un compte expiré n'existe plus dans l'annuaire : on ne s'en sert pas, et on libère l'identifiant s'il est automatique.
            List<Account> found = new ArrayList<>();
            for (Account candidate : accountProvider.findAll(employeeId, type, false)) {
                if (!schedule.hasEnded(candidate.getEndDate())) {
                    found.add(candidate);
                } else if (candidate.getSource() == AccountSource.ACTIVITY) {
                    accountManager.deleteAccount(candidate.getIdentifier());
                }
            }
            Account account = found.stream().filter(a -> a.getSource() != AccountSource.ACTIVITY).findFirst()
                    .or(() -> found.stream().findFirst()).orElse(null);
            if (account == null) {
                account = accountManager.createAccount(null, type, employeeId, null,
                        new AccountSchedule(start, enable, disable, end).normalized(today));
                account.setSource(AccountSource.ACTIVITY);
                account = accountProvider.save(account);
            } else if (account.getSource() == AccountSource.ACTIVITY && !schedule.hasEnded(account.getEndDate())) {
                LocalDate targetStart = schedule.hasStarted(account.getStartDate()) ? account.getStartDate() : start;
                AccountSchedule wanted = new AccountSchedule(targetStart, enable, disable, end).normalized(today);
                if (!Objects.equals(wanted.startDate(), account.getStartDate())
                        || !Objects.equals(wanted.enableDate(), account.getEnableDate())
                        || !Objects.equals(wanted.disableDate(), account.getDisableDate())
                        || !Objects.equals(wanted.endDate(), account.getEndDate())) {
                    accountManager.updateSchedule(account.getIdentifier(), wanted);
                }
            }
            accounts.put(type, account.getIdentifier());
        });
        return accounts;
    }

    /** Droit existant qui correspond à la période souhaitée : même début, ou droit déjà actif qui la recouvre. */
    private Optional<EffectiveRight> match(List<EffectiveRight> remaining, Period period, LocalDate today) {
        Optional<EffectiveRight> sameStart = remaining.stream()
                .filter(r -> r.getStartDate().equals(period.start())).findFirst();
        if (sameStart.isPresent()) {
            return sameStart;
        }
        return remaining.stream().filter(r -> schedule.hasStarted(r.getStartDate())
                && !period.start().isAfter(today) && r.period().overlaps(period)).findFirst();
    }

    /** Aligne un droit existant sur la période souhaitée : les ordres de retrait planifiés sont remplacés si la fin change. */
    private void align(EffectiveRight right, Period period) {
        boolean changed = false;
        if (!Objects.equals(right.getEndDate(), period.end())) {
            cancel(right.getRemoveOrderIds());
            right.getRemoveOrderIds().clear();
            right.setEndDate(period.end());
            scheduleRemoval(right, roleProvider.findByName(right.getRole()).orElse(null));
            changed = true;
        }
        if (!right.getStartDate().equals(period.start())) {
            right.setStartDate(period.start());
            changed = true;
        }
        if (changed) {
            rightProvider.save(right);
        }
    }

    private void grant(String employeeId, RightKey key, Period period, String account) {
        EffectiveRight right = new EffectiveRight();
        right.setEmployeeId(employeeId);
        right.setRole(key.role());
        right.setAccountType(key.accountType());
        right.setAccount(account);
        right.setStartDate(period.start());
        right.setEndDate(period.end());
        right.setCreatedAt(OffsetDateTime.now());
        Role role = roleProvider.findByName(key.role()).orElse(null);
        if (role != null) {
            // Les droits sont donnés à la création du compte, x jours avant le début (le compte reste désactivé jusqu'à son activation).
            OffsetDateTime addAt = schedule.startAt(period.start().minusDays(role.getLifecycle().create()));
            for (EntitlementRef entitlement : validator.deliverable(role, key.accountType())) {
                right.getAddOrderIds().add(submit(AssignmentOrder.Action.ADD, right, entitlement,
                        addAt, "right:" + account + ":" + key.role()));
            }
        }
        scheduleRemoval(right, role);
        rightProvider.save(right);
    }

    private void scheduleRemoval(EffectiveRight right, Role role) {
        if (right.getEndDate() == null || role == null) {
            return;
        }
        for (EntitlementRef entitlement : validator.deliverable(role, right.getAccountType())) {
            right.getRemoveOrderIds().add(submit(AssignmentOrder.Action.REMOVE, right, entitlement,
                    schedule.endAt(right.getEndDate()), "right:" + right.getAccount() + ":" + right.getRole() + ":end"));
        }
    }

    /** Retire un droit que plus rien ne justifie : annule ce qui est planifié, retire tout de suite ce qui est acquis. */
    private void revoke(EffectiveRight right) {
        cancel(right.getRemoveOrderIds());
        // Les droits sont donnés x jours avant le début : à partir de là, il faut les retirer et non plus annuler leur ajout.
        if (schedule.hasStarted(right.getStartDate().minusDays(lifecycleOf(right.getRole()).create()))) {
            roleProvider.findByName(right.getRole()).ifPresent(role -> validator
                    .deliverable(role, right.getAccountType())
                    .forEach(entitlement -> submit(AssignmentOrder.Action.REMOVE, right, entitlement, schedule.now(),
                            "right:" + right.getAccount() + ":" + right.getRole() + ":revoke")));
        } else {
            cancel(right.getAddOrderIds());
        }
        rightProvider.deleteById(right.getId());
    }

    private UUID submit(AssignmentOrder.Action action, EffectiveRight right, EntitlementRef entitlement,
            OffsetDateTime executeAt, String correlationId) {
        UUID id = UUID.randomUUID();
        orderPublisher.submit(new AssignmentOrder(id, action, right.getAccount(), right.getAccountType(), entitlement,
                executeAt, correlationId));
        return id;
    }

    private void cancel(List<UUID> orderIds) {
        orderIds.forEach(orderPublisher::cancel);
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw new InvalidAccountException("The end date cannot be before the start date");
        }
    }

    private void requireIdentity(String employeeId) {
        if (!identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The identity does not exist: " + employeeId);
        }
    }

    private void requireContract(String employeeId, Long contractId) {
        requireIdentity(employeeId);
        contractProvider.findById(contractId).filter(c -> employeeId.equals(c.getEmployeeId()))
                .orElseThrow(() -> new NotFoundException("The contract does not exist: " + contractId));
    }

    private Assignment findAssignment(String employeeId, Long assignmentId) {
        requireIdentity(employeeId);
        return assignmentProvider.findById(assignmentId).filter(a -> employeeId.equals(a.getEmployeeId()))
                .orElseThrow(() -> new NotFoundException("The assignment does not exist: " + assignmentId));
    }
}
