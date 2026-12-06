// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.AssignmentOrder;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.model.DriftKind;
import arckit.personmanager.domain.model.EffectiveRight;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.EntitlementTreatment;
import arckit.personmanager.domain.model.ObservedEntitlement;
import arckit.personmanager.domain.model.ObservedMembership;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.DirectoryObservationProvider;
import arckit.personmanager.domain.port.EffectiveRightProvider;
import arckit.personmanager.domain.port.OrderPublisher;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.service.DriftManager;
import arckit.personmanager.domain.service.OrderSchedule;

@Service
public class HexaDriftService implements DriftManager {

    private static final String EXTERNAL = "external";

    private final DirectoryObservationProvider observations;
    private final RoleProvider roleProvider;
    private final AccountProvider accountProvider;
    private final EffectiveRightProvider rightProvider;
    private final OrderPublisher orderPublisher;
    private final OrderSchedule schedule;
    private final ManagerScope scope;

    @Autowired
    HexaDriftService(DirectoryObservationProvider observations, RoleProvider roleProvider,
            AccountProvider accountProvider, EffectiveRightProvider rightProvider, OrderPublisher orderPublisher,
            OrderSchedule schedule, ManagerScope scope) {
        this.observations = observations;
        this.roleProvider = roleProvider;
        this.accountProvider = accountProvider;
        this.rightProvider = rightProvider;
        this.orderPublisher = orderPublisher;
        this.schedule = schedule;
        this.scope = scope;
    }

    @Override
    public List<Drift> getDrifts() {
        List<Role> roles = roleProvider.findAll();
        Map<String, List<String>> rolesByGroup = new HashMap<>();
        Map<String, Set<String>> groupsByRole = new HashMap<>();
        for (Role role : roles) {
            for (EntitlementRef ref : role.getEntitlements()) {
                String group = key(ref.name());
                rolesByGroup.computeIfAbsent(group, g -> new ArrayList<>()).add(role.getName());
                groupsByRole.computeIfAbsent(role.getName(), r -> new HashSet<>()).add(group);
            }
        }

        Map<String, Account> accounts = new HashMap<>();
        accountProvider.findAll(null, null, false).forEach(a -> accounts.put(key(a.getIdentifier()), a));

        // Groupes que les droits non expires donnent a chaque compte (un retrait le lendemain de la fin reste attendu).
        LocalDate today = LocalDate.now();
        Map<String, Set<String>> grantedByAccount = new HashMap<>();
        for (EffectiveRight right : rightProvider.findAll()) {
            Set<String> groups = groupsByRole.get(right.getRole());
            if (groups == null || (right.getEndDate() != null && right.getEndDate().isBefore(today))) {
                continue;
            }
            grantedByAccount.computeIfAbsent(key(right.getAccount()), a -> new HashSet<>()).addAll(groups);
        }

        List<Drift> drifts = new ArrayList<>();
        Set<String> deletedGroups = new HashSet<>();
        for (ObservedEntitlement group : observations.findAllEntitlements()) {
            if (group.isDeleted()) {
                deletedGroups.add(key(group.getName()));
            }
            if (!isOutsideArc(group.getOrigin())) {
                continue;
            }
            List<String> managing = rolesByGroup.getOrDefault(key(group.getName()), List.of());
            if (group.isDeleted() && !managing.isEmpty()) {
                drifts.add(new Drift(DriftKind.DELETED_ENTITLEMENT, group.getSystem(), group.getName(), null, null,
                        null, managing, group.getOrigin(), group.getLastEventAt()));
            } else if (!group.isDeleted() && managing.isEmpty() && group.getTreatment() == null) {
                drifts.add(new Drift(DriftKind.UNMANAGED_ENTITLEMENT, group.getSystem(), group.getName(), null, null,
                        null, List.of(), group.getOrigin(), group.getLastEventAt()));
            }
        }

        for (ObservedMembership membership : observations.findAllMemberships()) {
            String group = key(membership.getEntitlement());
            List<String> managing = rolesByGroup.getOrDefault(group, List.of());
            if (!isOutsideArc(membership.getOrigin()) || managing.isEmpty() || deletedGroups.contains(group)
                    || membership.getExceptionReason() != null) {
                continue;
            }
            Account account = match(membership, accounts);
            boolean justified = account != null
                    && grantedByAccount.getOrDefault(key(account.getIdentifier()), Set.of()).contains(group);
            DriftKind kind = null;
            if (membership.isPresent() && !justified) {
                kind = DriftKind.UNJUSTIFIED_MEMBERSHIP;
            } else if (!membership.isPresent() && justified) {
                kind = DriftKind.REMOVED_MEMBERSHIP;
            }
            if (kind != null) {
                drifts.add(new Drift(kind, membership.getSystem(), membership.getEntitlement(), membership.getMember(),
                        account == null ? null : account.getIdentifier(), account == null ? null : account.getIdentity(),
                        managing, membership.getOrigin(), membership.getLastEventAt()));
            }
        }

        drifts.sort(Comparator.comparing(Drift::detectedAt, Comparator.nullsLast(Comparator.<OffsetDateTime>reverseOrder())));
        return drifts;
    }

    @Override
    public List<ObservedMembership> getExceptions() {
        return observations.findAllMemberships().stream().filter(m -> m.getExceptionReason() != null).toList();
    }

    @Override
    public void removeMembership(Caller caller, String system, String entitlement, String member) {
        Drift drift = membershipDrift(system, entitlement, member, DriftKind.UNJUSTIFIED_MEMBERSHIP);
        if (!caller.isPublisher() && !scope.manages(caller, drift.employeeId())) {
            throw new NotAllowedException("You can only remove the members of the people of your teams");
        }
        Account account = drift.account() == null ? null : accountProvider.findByIdentifier(drift.account()).orElse(null);
        // Un membre qu'ARC ne connaît pas se retire par son identifiant d'annuaire, sans type de compte.
        String identifier = account != null ? account.getIdentifier()
                : rdnValue(member) != null ? rdnValue(member) : member;
        String accountType = account == null ? null : account.getType();
        Set<String> done = new HashSet<>();
        for (Role role : roleProvider.findAll()) {
            for (EntitlementRef ref : role.getEntitlements()) {
                if (key(ref.name()).equals(key(entitlement)) && done.add(key(ref.system()) + "|" + key(ref.name()))) {
                    orderPublisher.submit(new AssignmentOrder(UUID.randomUUID(), AssignmentOrder.Action.REMOVE,
                            identifier, accountType, ref, schedule.now(), "drift:" + identifier + ":" + ref.name()));
                }
            }
        }
    }

    @Override
    public ObservedMembership acceptException(Caller caller, String system, String entitlement, String member,
            String reason) {
        requirePublisher(caller);
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty()) {
            throw new InvalidAccountException("A reason is required to accept a drift as an exception");
        }
        if (text.length() > 500) {
            throw new InvalidAccountException("The reason is limited to 500 characters");
        }
        Drift drift = getDrifts().stream().filter(d -> d.member() != null && matches(d, system, entitlement, member))
                .findFirst().orElseThrow(() -> new NotFoundException("The drift does not exist"));
        ObservedMembership membership = observations.findMembership(drift.system(), drift.member(), drift.entitlement())
                .orElseThrow(() -> new NotFoundException("The membership is unknown"));
        membership.setExceptionReason(text);
        membership.setExceptionBy(caller.username());
        membership.setExceptionAt(OffsetDateTime.now());
        return observations.save(membership);
    }

    @Override
    public ObservedMembership revokeException(Caller caller, String system, String entitlement, String member) {
        requirePublisher(caller);
        ObservedMembership membership = observations.findMembership(system, member, entitlement)
                .filter(m -> m.getExceptionReason() != null)
                .orElseThrow(() -> new NotFoundException("There is no exception on this membership"));
        membership.setExceptionReason(null);
        membership.setExceptionBy(null);
        membership.setExceptionAt(null);
        return observations.save(membership);
    }

    private Drift membershipDrift(String system, String entitlement, String member, DriftKind kind) {
        return getDrifts().stream().filter(d -> d.kind() == kind && matches(d, system, entitlement, member)).findFirst()
                .orElseThrow(() -> new NotFoundException("The drift does not exist"));
    }

    private static boolean matches(Drift drift, String system, String entitlement, String member) {
        return key(drift.system()).equals(key(system)) && key(drift.entitlement()).equals(key(entitlement))
                && key(drift.member()).equals(key(member));
    }

    private static void requirePublisher(Caller caller) {
        if (!caller.isPublisher()) {
            throw new NotAllowedException("Only a publisher or an administrator can do this");
        }
    }

    @Override
    public List<ObservedEntitlement> getEntitlements() {
        return observations.findAllEntitlements().stream().filter(group -> !group.isDeleted()).toList();
    }

    @Override
    public ObservedEntitlement treat(String system, String name, EntitlementTreatment treatment, String product) {
        if (treatment == null) {
            throw new InvalidAccountException("A treatment is required");
        }
        if (treatment == EntitlementTreatment.PRODUCT && (product == null || product.isBlank())) {
            throw new InvalidAccountException("A product is required to attach a group to a product");
        }
        ObservedEntitlement group = find(system, name);
        if (group.isDeleted()) {
            throw new NotFoundException("The group no longer exists in the directory: " + name);
        }
        group.setTreatment(treatment);
        group.setProduct(treatment == EntitlementTreatment.PRODUCT ? product.trim() : null);
        group.setTreatedAt(OffsetDateTime.now());
        return observations.save(group);
    }

    @Override
    public ObservedEntitlement untreat(String system, String name) {
        ObservedEntitlement group = find(system, name);
        group.setTreatment(null);
        group.setProduct(null);
        group.setTreatedAt(null);
        return observations.save(group);
    }

    private ObservedEntitlement find(String system, String name) {
        return observations.findEntitlement(system, name)
                .orElseThrow(() -> new NotFoundException("The group is unknown: " + name));
    }

    /** Un evenement ecrit par ARC (arc-agent) n'est pas un ecart ; origine inconnue (null) : on ne peut pas l'exclure. */
    private static boolean isOutsideArc(String origin) {
        return origin == null || EXTERNAL.equalsIgnoreCase(origin);
    }

    /** Rapproche le membre d'un compte ARC par son nom, son nom affichable ou la valeur de son premier RDN. */
    private static Account match(ObservedMembership membership, Map<String, Account> accounts) {
        for (String candidate : new String[] { membership.getMember(), membership.getMemberDisplayName(),
                rdnValue(membership.getMember()) }) {
            if (candidate != null && !candidate.isBlank()) {
                Account account = accounts.get(key(candidate));
                if (account != null) {
                    return account;
                }
            }
        }
        return null;
    }

    private static String rdnValue(String dn) {
        if (dn == null) {
            return null;
        }
        int equals = dn.indexOf('=');
        if (equals < 0) {
            return null;
        }
        int comma = dn.indexOf(',', equals);
        return dn.substring(equals + 1, comma < 0 ? dn.length() : comma).trim();
    }

    private static String key(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
