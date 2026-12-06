// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.adapters.tenancy.CompanyContext;
import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.Identity;
import arckit.personmanager.domain.model.Team;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.TeamProvider;

class CredentialRoutingTest {

    private IdentityProvider identities;
    private TeamProvider teams;
    private CredentialRouting routing;

    @BeforeEach
    void setUp() {
        identities = mock(IdentityProvider.class);
        teams = mock(TeamProvider.class);
        routing = new CredentialRouting(identities, teams);
    }

    private Identity identity(String id, String email, String temporaryEmail) {
        Identity identity = new Identity();
        identity.setEmployeeId(id);
        identity.setEmail(email);
        identity.setTemporaryEmail(temporaryEmail);
        when(identities.findByEmployeeId(id)).thenReturn(Optional.of(identity));
        return identity;
    }

    private Team team(String name, String parent, List<String> managers) {
        Team team = new Team();
        team.setName(name);
        team.setParent(parent);
        team.setManagers(managers);
        when(teams.findByName(name)).thenReturn(Optional.of(team));
        return team;
    }

    @Test
    void carriesTheTenantAndTheAddressesOfTheIdentity() {
        identity("I000001", "marie@acme.example", "marie@perso.example");

        Map<String, String> result = CompanyContext.callAs("acme", () -> routing.forIdentity("I000001"));

        assertEquals("acme", result.get(AccountOrder.TENANT));
        assertEquals("marie@acme.example", result.get(AccountOrder.NOTIFY_EMAIL));
        assertEquals("marie@perso.example", result.get(AccountOrder.NOTIFY_TEMPORARY_EMAIL));
        assertFalse(result.containsKey(AccountOrder.NOTIFY_MANAGER_EMAIL));
    }

    @Test
    void omitsBlankAddresses() {
        identity("I000001", " ", null);

        Map<String, String> result = routing.forIdentity("I000001");

        assertEquals(Map.of(AccountOrder.TENANT, "default"), result);
    }

    @Test
    void theManagerOfTheTeamIsTheFallbackAndNeverThePersonHerself() {
        identity("I000001", null, null);
        identity("I000002", null, "chef@perso.example");
        Team compta = team("compta", null, List.of("I000001", "I000002"));
        when(teams.findByPerson("I000001")).thenReturn(List.of(compta));

        assertEquals("chef@perso.example", routing.forIdentity("I000001").get(AccountOrder.NOTIFY_MANAGER_EMAIL));
    }

    @Test
    void walksUpToTheParentTeamWhenTheTeamHasNoReachableManager() {
        identity("I000001", null, null);
        identity("I000003", "dir@acme.example", null);
        Team child = team("compta", "finance", List.of());
        team("finance", null, List.of("I000003"));
        when(teams.findByPerson("I000001")).thenReturn(List.of(child));

        assertEquals("dir@acme.example", routing.forIdentity("I000001").get(AccountOrder.NOTIFY_MANAGER_EMAIL));
    }

    @Test
    void aTeamCycleDoesNotLoop() {
        identity("I000001", null, null);
        Team a = team("a", "b", List.of());
        team("b", "a", List.of());
        when(teams.findByPerson("I000001")).thenReturn(List.of(a));

        assertFalse(routing.forIdentity("I000001").containsKey(AccountOrder.NOTIFY_MANAGER_EMAIL));
    }
}
