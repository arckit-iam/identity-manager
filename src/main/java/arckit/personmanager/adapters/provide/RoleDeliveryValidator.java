// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.model.AccountKind;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.port.AccountTypeCatalog;
import arckit.personmanager.domain.port.RoleProvider;
import arckit.personmanager.domain.port.ScopePolicy;

/** Vérifie qu'un rôle peut être délivré sur un type de compte : rôle existant, type utilisateur, niveau compatible. */
@Component
class RoleDeliveryValidator {

    private final RoleProvider roleProvider;
    private final AccountTypeCatalog catalog;
    private final ScopePolicy scopePolicy;

    @Autowired
    RoleDeliveryValidator(RoleProvider roleProvider, AccountTypeCatalog catalog, ScopePolicy scopePolicy) {
        this.roleProvider = roleProvider;
        this.catalog = catalog;
        this.scopePolicy = scopePolicy;
    }

    /**
     * Type de compte à utiliser pour délivrer le rôle : celui que le rôle désigne (un autre type est refusé), sinon celui
     * qui est donné, obligatoire dans ce cas.
     */
    String accountTypeFor(String roleName, String accountType) {
        Role role = roleProvider.findByName(roleName)
                .orElseThrow(() -> new InvalidAccountException("Unknown role: " + roleName));
        String given = accountType == null || accountType.isBlank() ? null : accountType.trim();
        String declared = role.getAccountType();
        if (declared == null) {
            if (given == null) {
                throw new InvalidAccountException(
                        "An account type is required: role " + roleName + " does not define one");
            }
            return given;
        }
        if (given != null && !given.equals(declared)) {
            throw new InvalidAccountException(
                    "Role " + roleName + " delivers accounts of type " + declared + ", not " + given);
        }
        return declared;
    }

    Role validate(String roleName, String accountType) {
        Role role = roleProvider.findByName(roleName)
                .orElseThrow(() -> new InvalidAccountException("Unknown role: " + roleName));
        AccountType type = catalog.findByName(accountType)
                .orElseThrow(() -> new InvalidAccountException("Unknown account type: " + accountType));
        if (type.kind() != AccountKind.USER) {
            throw new InvalidAccountException("Type " + accountType + " is not a user account type");
        }
        if (!scopePolicy.allows(role.getScope(), accountType)) {
            throw new InvalidAccountException("A " + role.getScope() + " role cannot be delivered on an account of type "
                    + accountType);
        }
        if (!role.getEntitlements().isEmpty() && role.getEntitlements().stream().noneMatch(type::accepts)) {
            throw new InvalidAccountException("Role " + roleName + " has no entitlement in " + type.directory()
                    + ", the directory of accounts of type " + accountType);
        }
        return role;
    }

    /** Types de compte utilisateur sur lesquels le rôle peut être délivré : celui qu'il déclare, sinon les compatibles. */
    java.util.List<String> deliverableTypes(Role role) {
        if (role.getAccountType() != null) {
            return java.util.List.of(role.getAccountType());
        }
        return catalog.findAll().stream()
                .filter(type -> type.kind() == AccountKind.USER)
                .filter(type -> scopePolicy.allows(role.getScope(), type.name()))
                .filter(type -> role.getEntitlements().isEmpty() || role.getEntitlements().stream().anyMatch(type::accepts))
                .map(AccountType::name)
                .toList();
    }

    /** Droits du rôle qui s'appliquent à un compte du type : seuls ceux de l'annuaire du type, s'il en déclare un. */
    java.util.List<EntitlementRef> deliverable(Role role, String accountType) {
        return catalog.findByName(accountType)
                .map(type -> role.getEntitlements().stream().filter(type::accepts).toList())
                .orElse(role.getEntitlements());
    }
}
