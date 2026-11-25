// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.adapters.provide;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import secop.idm1.domain.exception.InvalidAccountException;
import secop.idm1.domain.model.AccountKind;
import secop.idm1.domain.model.AccountType;
import secop.idm1.domain.model.Role;
import secop.idm1.domain.port.AccountTypeCatalog;
import secop.idm1.domain.port.RoleProvider;
import secop.idm1.domain.port.ScopePolicy;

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
        return role;
    }
}
