// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Team;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.TeamProvider;

class ManagerScopeTest {

    private AccountProvider accounts;
    private TeamProvider teams;
    private ManagerScope scope;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountProvider.class);
        teams = mock(TeamProvider.class);
        scope = new ManagerScope(accounts, teams);
    }

    private static Team team(String name, String parent, List<String> managers, List<String> members) {
        Team team = new Team();
        team.setName(name);
        team.setParent(parent);
        team.setManagers(new ArrayList<>(managers));
        team.setMembers(new ArrayList<>(members));
        return team;
    }

    private void account(String identifier, String identity) {
        Account account = new Account();
        account.setIdentifier(identifier);
        account.setIdentity(identity);
        when(accounts.findByIdentifier(identifier)).thenReturn(Optional.of(account));
    }

    @Test
    void aCallerWithoutNameOrAccountManagesNothing() {
        CallerProfile blank = scope.profile(new Caller(" ", Set.of()));
        CallerProfile unknown = scope.profile(new Caller("ghost", Set.of()));

        assertNull(blank.employeeId());
        assertNull(unknown.employeeId());
        assertEquals(List.of(), unknown.managedTeams());
        assertEquals(List.of(), unknown.managedPeople());
    }

    @Test
    void aManagerCoversHisTeamsAndTheirSubTeams() {
        account("bob", "I000010");
        when(teams.findAll()).thenReturn(List.of(
                team("direction", null, List.of("I000010"), List.of("I000010")),
                team("service", "direction", List.of(), List.of("I000011", "I000012")),
                team("other", null, List.of("I000099"), List.of("I000013"))));

        CallerProfile profile = scope.profile(new Caller("bob", Set.of()));

        assertEquals("I000010", profile.employeeId());
        assertEquals(List.of("direction", "service"), profile.managedTeams());
        assertEquals(List.of("I000010", "I000011", "I000012"), profile.managedPeople());
        assertTrue(scope.manages(new Caller("bob", Set.of()), "I000011"));
        assertFalse(scope.manages(new Caller("bob", Set.of()), "I000013"));
        assertFalse(scope.manages(new Caller("bob", Set.of()), null));
    }

    @Test
    void aLoopInTheTeamHierarchyDoesNotHang() {
        account("bob", "I000010");
        when(teams.findAll()).thenReturn(List.of(
                team("a", "b", List.of(), List.of("I000011")),
                team("b", "a", List.of(), List.of("I000012"))));

        assertEquals(List.of(), scope.profile(new Caller("bob", Set.of())).managedTeams());
    }
}
