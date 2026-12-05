// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Team;

class JpaTeamProviderTest {

    private JpaTeamRepository teams;
    private JpaIdentityRepository identities;
    private JpaTeamProvider provider;

    @BeforeEach
    void setUp() {
        teams = mock(JpaTeamRepository.class);
        identities = mock(JpaIdentityRepository.class);
        provider = new JpaTeamProvider(teams, identities);
        when(teams.saveAndFlush(any(TeamEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static IdentityEntity identity(long id, String employeeId) {
        IdentityEntity identity = new IdentityEntity();
        identity.setId(id);
        identity.setEmployeeId(employeeId);
        return identity;
    }

    private static TeamEntity entity(long id, String name, Long parentId) {
        TeamEntity entity = new TeamEntity();
        entity.setId(id);
        entity.setName(name);
        entity.setParentId(parentId);
        return entity;
    }

    @Test
    void savesATeamResolvingParentAndPeopleToTheirIds() {
        when(teams.findByName("direction")).thenReturn(Optional.of(entity(1L, "direction", null)));
        when(teams.findById(1L)).thenReturn(Optional.of(entity(1L, "direction", null)));
        when(identities.findByEmployeeId("I000001")).thenReturn(Optional.of(identity(10L, "I000001")));
        when(identities.findByEmployeeId("I000002")).thenReturn(Optional.of(identity(20L, "I000002")));
        when(identities.findAllById(Set.of(10L))).thenReturn(List.of(identity(10L, "I000001")));
        when(identities.findAllById(Set.of(20L))).thenReturn(List.of(identity(20L, "I000002")));
        Team team = new Team();
        team.setName("finance");
        team.setParent("direction");
        team.setMembers(List.of("I000001"));
        team.setManagers(List.of("I000002"));

        Team saved = provider.save(team);

        assertEquals("finance", saved.getName());
        assertEquals("direction", saved.getParent());
        assertEquals(List.of("I000001"), saved.getMembers());
        assertEquals(List.of("I000002"), saved.getManagers());
        assertTrue(saved.getCreatedAt() != null);
    }

    @Test
    void savingWithAnUnknownIdentityFails() {
        Team team = new Team();
        team.setName("finance");
        team.setMembers(List.of("I999999"));
        when(identities.findByEmployeeId("I999999")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> provider.save(team));
    }

    @Test
    void aTopLevelTeamHasNoParent() {
        when(teams.findByName("direction")).thenReturn(Optional.of(entity(1L, "direction", null)));

        assertNull(provider.findByName("direction").orElseThrow().getParent());
    }

    @Test
    void findsAllSortedByName() {
        when(teams.findAll(any(Sort.class))).thenReturn(List.of(entity(1L, "a", null), entity(2L, "b", null)));

        assertEquals(2, provider.findAll().size());
        verify(teams).findAll(Sort.by("name"));
    }

    @Test
    void findsTeamsOfAPersonAndNothingForAnUnknownOne() {
        when(identities.findByEmployeeId("I000001")).thenReturn(Optional.of(identity(10L, "I000001")));
        when(identities.findByEmployeeId("I999999")).thenReturn(Optional.empty());
        when(teams.findByPerson(10L)).thenReturn(List.of(entity(2L, "finance", null)));

        assertEquals("finance", provider.findByPerson("I000001").get(0).getName());
        assertTrue(provider.findByPerson("I999999").isEmpty());
    }

    @Test
    void hasChildrenAndDeleteDelegate() {
        TeamEntity direction = entity(1L, "direction", null);
        when(teams.findByName("direction")).thenReturn(Optional.of(direction));
        when(teams.findByName("absent")).thenReturn(Optional.empty());
        when(teams.existsByParentId(1L)).thenReturn(true);

        assertTrue(provider.hasChildren("direction"));
        provider.deleteByName("direction");
        provider.deleteByName("absent");

        verify(teams).delete(direction);
    }
}
