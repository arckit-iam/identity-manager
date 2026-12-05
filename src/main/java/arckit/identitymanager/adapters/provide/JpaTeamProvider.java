// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Team;
import arckit.identitymanager.domain.port.TeamProvider;

@Repository
public class JpaTeamProvider implements TeamProvider {

    private final JpaTeamRepository teamRepository;
    private final JpaIdentityRepository identityRepository;

    @Autowired
    public JpaTeamProvider(JpaTeamRepository teamRepository, JpaIdentityRepository identityRepository) {
        this.teamRepository = teamRepository;
        this.identityRepository = identityRepository;
    }

    @Override
    public Team save(Team team) {
        TeamEntity entity = team.getId() == null ? new TeamEntity()
                : teamRepository.findById(team.getId()).orElseGet(TeamEntity::new);
        entity.setName(team.getName());
        entity.setDescription(team.getDescription());
        entity.setParentId(team.getParent() == null ? null : teamRepository.findByName(team.getParent())
                .orElseThrow(() -> new NotFoundException("The parent team does not exist: " + team.getParent()))
                .getId());
        entity.setMemberIds(identityIds(team.getMembers()));
        entity.setManagerIds(identityIds(team.getManagers()));
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(team.getCreatedAt() != null ? team.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(teamRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Team> findByName(String name) {
        return teamRepository.findByName(name).map(this::toDomain);
    }

    @Override
    public boolean existsByName(String name) {
        return teamRepository.existsByName(name);
    }

    @Override
    public List<Team> findAll() {
        return teamRepository.findAll(Sort.by("name")).stream().map(this::toDomain).toList();
    }

    @Override
    public List<Team> findByPerson(String employeeId) {
        return identityRepository.findByEmployeeId(employeeId)
                .map(identity -> teamRepository.findByPerson(identity.getId()).stream().map(this::toDomain).toList())
                .orElse(List.of());
    }

    @Override
    public boolean hasChildren(String name) {
        return teamRepository.findByName(name).map(t -> teamRepository.existsByParentId(t.getId())).orElse(false);
    }

    @Override
    public void deleteByName(String name) {
        teamRepository.findByName(name).ifPresent(teamRepository::delete);
    }

    private Set<Long> identityIds(List<String> employeeIds) {
        Set<Long> ids = new LinkedHashSet<>();
        for (String employeeId : employeeIds) {
            ids.add(identityRepository.findByEmployeeId(employeeId)
                    .orElseThrow(() -> new NotFoundException("The identity does not exist: " + employeeId)).getId());
        }
        return ids;
    }

    private List<String> employeeIds(Set<Long> identityIds) {
        return identityRepository.findAllById(identityIds).stream().map(IdentityEntity::getEmployeeId).sorted()
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
    }

    private Team toDomain(TeamEntity entity) {
        Team team = new Team();
        team.setId(entity.getId());
        team.setName(entity.getName());
        team.setDescription(entity.getDescription());
        team.setParent(entity.getParentId() == null ? null
                : teamRepository.findById(entity.getParentId()).map(TeamEntity::getName).orElse(null));
        team.setMembers(employeeIds(entity.getMemberIds()));
        team.setManagers(employeeIds(entity.getManagerIds()));
        team.setCreatedAt(entity.getCreatedAt());
        return team;
    }
}
