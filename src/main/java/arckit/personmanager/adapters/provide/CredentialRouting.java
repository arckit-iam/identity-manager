// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import arckit.personmanager.adapters.tenancy.CompanyContext;
import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.Identity;
import arckit.personmanager.domain.model.Team;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.TeamProvider;

/**
 * Informations jointes à la création d'un compte pour que l'agent en remette les identifiants : l'entreprise et les
 * adresses candidates. Le choix du destinataire revient à l'agent (adresse d'entreprise, sinon adresse temporaire,
 * sinon responsable) ; ce composant ne transmet que des adresses, jamais de secret.
 */
@Component
class CredentialRouting {

    private static final int MAX_DEPTH = 10;

    private final IdentityProvider identityProvider;
    private final TeamProvider teamProvider;

    @Autowired
    CredentialRouting(IdentityProvider identityProvider, TeamProvider teamProvider) {
        this.identityProvider = identityProvider;
        this.teamProvider = teamProvider;
    }

    Map<String, String> forIdentity(String employeeId) {
        Map<String, String> routing = new LinkedHashMap<>();
        routing.put(AccountOrder.TENANT, CompanyContext.current());
        Optional<Identity> identity = employeeId == null ? Optional.empty()
                : identityProvider.findByEmployeeId(employeeId);
        identity.ifPresent(i -> {
            put(routing, AccountOrder.NOTIFY_EMAIL, i.getEmail());
            put(routing, AccountOrder.NOTIFY_TEMPORARY_EMAIL, i.getTemporaryEmail());
        });
        put(routing, AccountOrder.NOTIFY_MANAGER_EMAIL, managerEmail(employeeId));
        return routing;
    }

    /**
     * Adresse du premier responsable (hors la personne elle-même) de ses équipes, en remontant à l'équipe parente tant
     * qu'une équipe n'a pas de responsable joignable.
     */
    private String managerEmail(String employeeId) {
        if (employeeId == null) {
            return null;
        }
        for (Team team : teamProvider.findByPerson(employeeId)) {
            Set<String> seen = new HashSet<>();
            Team current = team;
            for (int depth = 0; current != null && depth < MAX_DEPTH && seen.add(current.getName()); depth++) {
                for (String manager : current.getManagers()) {
                    if (!manager.equals(employeeId)) {
                        String email = identityProvider.findByEmployeeId(manager).map(CredentialRouting::address)
                                .orElse(null);
                        if (email != null) {
                            return email;
                        }
                    }
                }
                current = current.getParent() == null ? null : teamProvider.findByName(current.getParent()).orElse(null);
            }
        }
        return null;
    }

    private static String address(Identity identity) {
        if (identity.getEmail() != null && !identity.getEmail().isBlank()) {
            return identity.getEmail();
        }
        return identity.getTemporaryEmail() != null && !identity.getTemporaryEmail().isBlank()
                ? identity.getTemporaryEmail() : null;
    }

    private static void put(Map<String, String> routing, String key, String value) {
        if (value != null && !value.isBlank()) {
            routing.put(key, value);
        }
    }
}
