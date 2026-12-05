// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.TeamConflictException;
import arckit.identitymanager.domain.model.Team;
import arckit.identitymanager.domain.port.IdentityProvider;
import arckit.identitymanager.domain.port.TeamProvider;
import arckit.identitymanager.domain.service.TeamManager;

@Service
public class HexaTeamService implements TeamManager {

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,99}");
    private static final int MAX_DESCRIPTION = 500;

    private final TeamProvider teamProvider;
    private final IdentityProvider identityProvider;

    @Autowired
    HexaTeamService(TeamProvider teamProvider, IdentityProvider identityProvider) {
        this.teamProvider = teamProvider;
        this.identityProvider = identityProvider;
    }

    @Override
    public List<Team> getTeams() {
        return teamProvider.findAll();
    }

    @Override
    public Team getTeam(String name) {
        return teamProvider.findByName(name)
                .orElseThrow(() -> new NotFoundException("The team does not exist: " + name));
    }

    @Override
    public List<Team> getTeamsOf(String employeeId) {
        requireIdentity(employeeId);
        return teamProvider.findByPerson(employeeId);
    }

    @Override
    public Team createTeam(String name, String description, String parent) {
        String teamName = name == null ? "" : name.trim();
        if (!NAME.matcher(teamName).matches()) {
            throw new InvalidAccountException(
                    "Invalid team name: lowercase letters, digits, '.', '_' or '-', 100 characters at most");
        }
        if (teamProvider.existsByName(teamName)) {
            throw new TeamConflictException("A team with this name already exists: " + teamName);
        }
        Team team = new Team();
        team.setName(teamName);
        team.setCreatedAt(OffsetDateTime.now());
        return teamProvider.save(fill(team, description, parent));
    }

    @Override
    public Team updateTeam(String name, String description, String parent) {
        return teamProvider.save(fill(getTeam(name), description, parent));
    }

    @Override
    public void deleteTeam(String name) {
        getTeam(name);
        if (teamProvider.hasChildren(name)) {
            throw new TeamConflictException("The team has sub-teams: " + name);
        }
        teamProvider.deleteByName(name);
    }

    @Override
    public Team addMember(String name, String employeeId) {
        Team team = getTeam(name);
        requireIdentity(employeeId);
        if (!team.getMembers().contains(employeeId)) {
            team.getMembers().add(employeeId);
            return teamProvider.save(team);
        }
        return team;
    }

    @Override
    public Team removeMember(String name, String employeeId) {
        Team team = getTeam(name);
        if (team.getMembers().remove(employeeId)) {
            return teamProvider.save(team);
        }
        return team;
    }

    @Override
    public Team addManager(String name, String employeeId) {
        Team team = getTeam(name);
        requireIdentity(employeeId);
        if (!team.getManagers().contains(employeeId)) {
            team.getManagers().add(employeeId);
            return teamProvider.save(team);
        }
        return team;
    }

    @Override
    public Team removeManager(String name, String employeeId) {
        Team team = getTeam(name);
        if (team.getManagers().remove(employeeId)) {
            return teamProvider.save(team);
        }
        return team;
    }

    private Team fill(Team team, String description, String parent) {
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > MAX_DESCRIPTION) {
            throw new InvalidAccountException("The team description is limited to " + MAX_DESCRIPTION + " characters");
        }
        team.setDescription(text);
        team.setParent(checkParent(team.getName(), parent));
        return team;
    }

    /** Le parent doit exister et ne pas descendre de l'équipe elle-même (ni être elle-même). */
    private String checkParent(String name, String parent) {
        if (parent == null || parent.isBlank()) {
            return null;
        }
        String parentName = parent.trim();
        String ancestor = parentName;
        while (ancestor != null) {
            if (ancestor.equals(name)) {
                throw new InvalidAccountException("A team cannot be its own ancestor: " + name);
            }
            Team found = teamProvider.findByName(ancestor).orElseThrow(
                    () -> new InvalidAccountException("The parent team does not exist: " + parentName));
            ancestor = found.getParent();
        }
        return parentName;
    }

    private void requireIdentity(String employeeId) {
        if (employeeId == null || !identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The identity does not exist: " + employeeId);
        }
    }
}
