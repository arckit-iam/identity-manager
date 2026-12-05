// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.TeamConflictException;
import arckit.identitymanager.domain.model.Team;
import arckit.identitymanager.domain.port.IdentityProvider;
import arckit.identitymanager.domain.port.TeamProvider;

class HexaTeamServiceTest {

    private final Map<String, Team> store = new LinkedHashMap<>();
    private TeamProvider teams;
    private IdentityProvider identities;
    private HexaTeamService service;

    @BeforeEach
    void setUp() {
        teams = mock(TeamProvider.class);
        identities = mock(IdentityProvider.class);
        when(teams.save(any(Team.class))).thenAnswer(i -> {
            Team team = i.getArgument(0);
            store.put(team.getName(), team);
            return team;
        });
        when(teams.findByName(any())).thenAnswer(i -> Optional.ofNullable(store.get(i.<String>getArgument(0))));
        when(teams.existsByName(any())).thenAnswer(i -> store.containsKey(i.<String>getArgument(0)));
        when(teams.hasChildren(any())).thenAnswer(
                i -> store.values().stream().anyMatch(t -> i.getArgument(0).equals(t.getParent())));
        when(identities.existsByEmployeeId("I000001")).thenReturn(true);
        when(identities.existsByEmployeeId("I000002")).thenReturn(true);
        service = new HexaTeamService(teams, identities);
    }

    @Test
    void createsATeamWithAParent() {
        service.createTeam("direction", "Direction", null);

        Team created = service.createTeam(" finance ", "  Finance ", "direction");

        assertEquals("finance", created.getName());
        assertEquals("Finance", created.getDescription());
        assertEquals("direction", created.getParent());
        assertNull(service.getTeam("direction").getParent());
    }

    @Test
    void rejectsInvalidNamesDuplicatesAndUnknownParents() {
        service.createTeam("finance", null, null);

        assertThrows(InvalidAccountException.class, () -> service.createTeam("Finance", null, null));
        assertThrows(InvalidAccountException.class, () -> service.createTeam(null, null, null));
        assertThrows(TeamConflictException.class, () -> service.createTeam("finance", null, null));
        assertThrows(InvalidAccountException.class, () -> service.createTeam("rh", null, "absent"));
        assertThrows(InvalidAccountException.class, () -> service.createTeam("rh", "x".repeat(501), null));
    }

    @Test
    void aTeamCannotBecomeItsOwnAncestor() {
        service.createTeam("a", null, null);
        service.createTeam("b", null, "a");
        service.createTeam("c", null, "b");

        assertThrows(InvalidAccountException.class, () -> service.updateTeam("a", null, "a"));
        assertThrows(InvalidAccountException.class, () -> service.updateTeam("a", null, "c"));
        assertEquals("b", service.updateTeam("c", "Feuille", "b").getParent());
        assertNull(service.updateTeam("c", null, " ").getParent());
    }

    @Test
    void unknownTeamIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.getTeam("absent"));
        assertThrows(NotFoundException.class, () -> service.addMember("absent", "I000001"));
    }

    @Test
    void deletingATeamWithSubTeamsIsRefused() {
        service.createTeam("a", null, null);
        service.createTeam("b", null, "a");

        assertThrows(TeamConflictException.class, () -> service.deleteTeam("a"));
        verify(teams, never()).deleteByName("a");
        service.deleteTeam("b");
        verify(teams).deleteByName("b");
    }

    @Test
    void membersAndManagersMustBeKnownIdentitiesAndAreAddedOnce() {
        service.createTeam("finance", null, null);

        service.addMember("finance", "I000001");
        service.addMember("finance", "I000001");
        service.addManager("finance", "I000002");
        Team team = service.addManager("finance", "I000002");

        assertEquals(List.of("I000001"), team.getMembers());
        assertEquals(List.of("I000002"), team.getManagers());
        assertThrows(NotFoundException.class, () -> service.addMember("finance", "I999999"));
        assertThrows(NotFoundException.class, () -> service.addManager("finance", "I999999"));
    }

    @Test
    void removalIsIdempotent() {
        service.createTeam("finance", null, null);
        service.addMember("finance", "I000001");
        service.addManager("finance", "I000001");

        assertTrue(service.removeMember("finance", "I000001").getMembers().isEmpty());
        assertTrue(service.removeMember("finance", "I000001").getMembers().isEmpty());
        assertTrue(service.removeManager("finance", "I000001").getManagers().isEmpty());
        assertTrue(service.removeManager("finance", "I000001").getManagers().isEmpty());
    }

    @Test
    void teamsOfAnIdentityRequireTheIdentityToExist() {
        when(teams.findByPerson("I000001")).thenReturn(List.of(new Team()));

        assertEquals(1, service.getTeamsOf("I000001").size());
        assertThrows(NotFoundException.class, () -> service.getTeamsOf("I999999"));
    }
}
