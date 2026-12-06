// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Team;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.TeamProvider;

/**
 * Périmètre d'un responsable d'équipe : l'appelant est rapproché d'une personne par l'identifiant d'un compte corrélé
 * (son identifiant de connexion), puis des équipes qu'elle dirige. Il couvre aussi les sous-équipes de ces équipes.
 */
@Component
class ManagerScope {

    private final AccountProvider accountProvider;
    private final TeamProvider teamProvider;

    @Autowired
    ManagerScope(AccountProvider accountProvider, TeamProvider teamProvider) {
        this.accountProvider = accountProvider;
        this.teamProvider = teamProvider;
    }

    CallerProfile profile(Caller caller) {
        String employeeId = employeeIdOf(caller);
        if (employeeId == null) {
            return new CallerProfile(caller.username(), null, List.of(), List.of());
        }
        List<Team> all = teamProvider.findAll();
        Map<String, Team> byName = all.stream().collect(Collectors.toMap(Team::getName, Function.identity()));
        Set<String> managed = new LinkedHashSet<>();
        Set<String> people = new LinkedHashSet<>();
        for (Team team : all) {
            if (isManagedBy(team, employeeId, byName)) {
                managed.add(team.getName());
                people.addAll(team.getMembers());
            }
        }
        return new CallerProfile(caller.username(), employeeId, List.copyOf(managed), List.copyOf(people));
    }

    /** L'appelant dirige-t-il une équipe (ou une équipe parente) dont {@code employeeId} est membre ? */
    boolean manages(Caller caller, String employeeId) {
        return employeeId != null && profile(caller).managedPeople().contains(employeeId);
    }

    private String employeeIdOf(Caller caller) {
        if (caller.username() == null || caller.username().isBlank()) {
            return null;
        }
        Optional<Account> account = accountProvider.findByIdentifier(caller.username());
        return account.map(Account::getIdentity).orElse(null);
    }

    private static boolean isManagedBy(Team team, String employeeId, Map<String, Team> byName) {
        Set<String> seen = new HashSet<>();
        List<Team> chain = new ArrayList<>();
        for (Team current = team; current != null && seen.add(current.getName()); current = byName.get(current.getParent())) {
            chain.add(current);
        }
        return chain.stream().anyMatch(t -> t.getManagers().contains(employeeId));
    }
}
