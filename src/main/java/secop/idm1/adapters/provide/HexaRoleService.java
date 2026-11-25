// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import secop.idm1.domain.exception.InvalidAccountException;
import secop.idm1.domain.exception.NotFoundException;
import secop.idm1.domain.exception.RoleConflictException;
import secop.idm1.domain.model.EntitlementRef;
import secop.idm1.domain.model.Role;
import secop.idm1.domain.model.Scope;
import secop.idm1.domain.port.ActivityProvider;
import secop.idm1.domain.port.AssignmentProvider;
import secop.idm1.domain.port.RoleProvider;
import secop.idm1.domain.service.RoleManager;

@Service
public class HexaRoleService implements RoleManager {

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,99}");
    private static final int MAX_DESCRIPTION = 500;
    private static final int MAX_ENTITLEMENT_FIELD = 255;

    private final RoleProvider roleProvider;
    private final ActivityProvider activityProvider;
    private final AssignmentProvider assignmentProvider;

    @Autowired
    HexaRoleService(RoleProvider roleProvider, ActivityProvider activityProvider,
            AssignmentProvider assignmentProvider) {
        this.roleProvider = roleProvider;
        this.activityProvider = activityProvider;
        this.assignmentProvider = assignmentProvider;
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
    public Role createRole(String name, String description, String scope, List<EntitlementRef> entitlements) {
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
        return roleProvider.save(fill(role, description, scope, entitlements));
    }

    @Override
    public Role updateRole(String name, String description, String scope, List<EntitlementRef> entitlements) {
        return roleProvider.save(fill(getRole(name), description, scope, entitlements));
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

    private Role fill(Role role, String description, String scope, List<EntitlementRef> entitlements) {
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > MAX_DESCRIPTION) {
            throw new InvalidAccountException("The role description is limited to " + MAX_DESCRIPTION + " characters");
        }
        role.setDescription(text);
        role.setScope(Scope.parse(scope));
        role.setEntitlements(clean(entitlements));
        return role;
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
