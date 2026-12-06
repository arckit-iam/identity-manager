// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
import arckit.identitymanager.domain.service.DriftManager;

@Service
public class HexaDriftService implements DriftManager {

    private static final String EXTERNAL = "external";

    private final DirectoryObservationProvider observations;
    private final RoleProvider roleProvider;
    private final AccountProvider accountProvider;
    private final EffectiveRightProvider rightProvider;

    @Autowired
    HexaDriftService(DirectoryObservationProvider observations, RoleProvider roleProvider,
            AccountProvider accountProvider, EffectiveRightProvider rightProvider) {
        this.observations = observations;
        this.roleProvider = roleProvider;
        this.accountProvider = accountProvider;
        this.rightProvider = rightProvider;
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
            if (!isOutsideArc(membership.getOrigin()) || managing.isEmpty() || deletedGroups.contains(group)) {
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
