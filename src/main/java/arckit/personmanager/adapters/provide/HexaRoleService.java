// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.exception.RoleConflictException;
import arckit.personmanager.domain.model.AccountKind;
import arckit.personmanager.domain.model.AccountLifecycle;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.Scope;
import arckit.personmanager.domain.model.ValidationLevel;
import arckit.personmanager.domain.port.AccountTypeCatalog;
import arckit.personmanager.domain.port.ActivityProvider;
import arckit.personmanager.domain.port.AssignmentProvider;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.port.ScopePolicy;
import arckit.personmanager.domain.service.RoleManager;

@Service
public class HexaRoleService implements RoleManager {

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,99}");
    private static final int MAX_DESCRIPTION = 500;
    private static final int MAX_ENTITLEMENT_FIELD = 255;

    private final RoleProvider roleProvider;
    private final ActivityProvider activityProvider;
    private final AssignmentProvider assignmentProvider;
    private final AccountTypeCatalog accountTypes;
    private final ScopePolicy scopePolicy;

    @Autowired
    HexaRoleService(RoleProvider roleProvider, ActivityProvider activityProvider,
            AssignmentProvider assignmentProvider, AccountTypeCatalog accountTypes, ScopePolicy scopePolicy) {
        this.roleProvider = roleProvider;
        this.activityProvider = activityProvider;
        this.assignmentProvider = assignmentProvider;
        this.accountTypes = accountTypes;
        this.scopePolicy = scopePolicy;
    }

    @Override
    public List<Role> getRoles() {
        return roleProvider.findAll();
    }

    @Override
    public Role getRole(String name) {
        return roleProvider.findByName(name)
                .orElseThrow(() -> new NotFoundException("The role does not exist: " + name));
    }

    @Override
    public Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle, List<ValidationLevel> validationLevels) {
        String roleName = name == null ? "" : name.trim();
        if (!NAME.matcher(roleName).matches()) {
            throw new InvalidAccountException(
                    "Invalid role name: lowercase letters, digits, '.', '_' or '-', 100 characters at most");
        }
        if (roleProvider.existsByName(roleName)) {
            throw new RoleConflictException("A role with this name already exists: " + roleName);
        }
        Role role = new Role();
        role.setName(roleName);
        role.setCreatedAt(OffsetDateTime.now());
        return roleProvider.save(fill(role, description, scope, entitlements, accountType, lifecycle, validationLevels));
    }

    @Override
    public Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle, List<ValidationLevel> validationLevels) {
        Role role = getRole(name);
        String newType = blankToNull(accountType);
        if (!Objects.equals(role.getAccountType(), newType)
                && (activityProvider.existsByRole(name) || assignmentProvider.existsByRole(name))) {
            throw new RoleConflictException(
                    "The account type of a role cannot change while it is used by an activity or an assignment: " + name);
        }
        return roleProvider.save(fill(role, description, scope, entitlements, newType, lifecycle, validationLevels));
    }

    @Override
    public void deleteRole(String name) {
        getRole(name);
        if (activityProvider.existsByRole(name)) {
            throw new RoleConflictException("The role is used by an activity: " + name);
        }
        if (assignmentProvider.existsByRole(name)) {
            throw new RoleConflictException("The role is assigned to identities: " + name);
        }
        roleProvider.deleteByName(name);
    }

    private Role fill(Role role, String description, String scope, List<EntitlementRef> entitlements,
            String accountType, AccountLifecycle lifecycle, List<ValidationLevel> validationLevels) {
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > MAX_DESCRIPTION) {
            throw new InvalidAccountException("The role description is limited to " + MAX_DESCRIPTION + " characters");
        }
        role.setDescription(text);
        role.setScope(Scope.parse(scope));
        role.setEntitlements(clean(entitlements));
        String type = blankToNull(accountType);
        if (type != null) {
            checkAccountType(role, type);
        }
        role.setAccountType(type);
        role.setLifecycle(lifecycle == null ? AccountLifecycle.DEFAULT : lifecycle);
        role.setValidationLevels(cleanLevels(validationLevels));
        return role;
    }

    private static List<ValidationLevel> cleanLevels(List<ValidationLevel> levels) {
        if (levels == null) {
            return new ArrayList<>();
        }
        if (levels.stream().anyMatch(Objects::isNull)) {
            throw new InvalidAccountException("A validation level is invalid");
        }
        if (new HashSet<>(levels).size() != levels.size()) {
            throw new InvalidAccountException("A validation level can only appear once");
        }
        return new ArrayList<>(levels);
    }

    /** Le type doit exister, être un type utilisateur, accepter le niveau du rôle et pouvoir porter au moins un de ses droits. */
    private void checkAccountType(Role role, String type) {
        AccountType accountType = accountTypes.findByName(type)
                .orElseThrow(() -> new InvalidAccountException("Unknown account type: " + type));
        if (accountType.kind() != AccountKind.USER) {
            throw new InvalidAccountException("Type " + type + " is not a user account type");
        }
        if (!scopePolicy.allows(role.getScope(), type)) {
            throw new InvalidAccountException(
                    "A " + role.getScope() + " role cannot be delivered on an account of type " + type);
        }
        if (role.getEntitlements().stream().noneMatch(accountType::accepts)) {
            throw new InvalidAccountException("The role has no entitlement in " + accountType.directory()
                    + ", the directory of accounts of type " + type);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static List<EntitlementRef> clean(List<EntitlementRef> entitlements) {
        if (entitlements == null || entitlements.isEmpty()) {
            throw new InvalidAccountException("A role needs at least one entitlement");
        }
        Set<EntitlementRef> seen = new HashSet<>();
        List<EntitlementRef> cleaned = new ArrayList<>();
        for (EntitlementRef entitlement : entitlements) {
            if (entitlement == null || isBlank(entitlement.system()) || isBlank(entitlement.name())) {
                throw new InvalidAccountException("Each entitlement needs a system and a name");
            }
            EntitlementRef trimmed = new EntitlementRef(entitlement.system().trim(), entitlement.name().trim());
            if (trimmed.system().length() > MAX_ENTITLEMENT_FIELD || trimmed.name().length() > MAX_ENTITLEMENT_FIELD) {
                throw new InvalidAccountException(
                        "An entitlement system or name is limited to " + MAX_ENTITLEMENT_FIELD + " characters");
            }
            if (!seen.add(trimmed)) {
                throw new InvalidAccountException(
                        "Duplicate entitlement: " + trimmed.system() + " / " + trimmed.name());
            }
            cleaned.add(trimmed);
        }
        return cleaned;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
