// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import arckit.identitymanager.adapters.tenancy.RequiresFeature;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.service.TeamManager;

@RequiresFeature("teams")
@RestController
public class RestTeamController {

    private final TeamManager teamManager;
    private final DtoMapper mapper;

    @Autowired
    public RestTeamController(TeamManager teamManager, DtoMapper mapper) {
        this.teamManager = teamManager;
        this.mapper = mapper;
    }

    @GetMapping("/teams")
    public List<TeamDto> getTeams() {
        return teamManager.getTeams().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/teams/{name}")
    public TeamDto getTeam(@PathVariable String name) {
        return mapper.toDto(teamManager.getTeam(name));
    }

    /** Équipes dont l'identité est membre ou responsable. */
    @GetMapping("/identities/{employeeId}/teams")
    public List<TeamDto> getTeamsOf(@PathVariable String employeeId) {
        return teamManager.getTeamsOf(employeeId).stream().map(mapper::toDto).toList();
    }

    @PostMapping("/teams")
    public ResponseEntity<TeamDto> createTeam(@RequestBody TeamRequest request) {
        TeamDto created = mapper.toDto(teamManager.createTeam(request.name(), request.description(), request.parent()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/teams/{name}")
    public TeamDto updateTeam(@PathVariable String name, @RequestBody TeamRequest request) {
        if (request.name() != null && !request.name().equals(name)) {
            throw new InvalidAccountException("A team cannot be renamed");
        }
        return mapper.toDto(teamManager.updateTeam(name, request.description(), request.parent()));
    }

    @DeleteMapping("/teams/{name}")
    public ResponseEntity<Void> deleteTeam(@PathVariable String name) {
        teamManager.deleteTeam(name);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/teams/{name}/members/{employeeId}")
    public TeamDto addMember(@PathVariable String name, @PathVariable String employeeId) {
        return mapper.toDto(teamManager.addMember(name, employeeId));
    }

    @DeleteMapping("/teams/{name}/members/{employeeId}")
    public TeamDto removeMember(@PathVariable String name, @PathVariable String employeeId) {
        return mapper.toDto(teamManager.removeMember(name, employeeId));
    }

    @PutMapping("/teams/{name}/managers/{employeeId}")
    public TeamDto addManager(@PathVariable String name, @PathVariable String employeeId) {
        return mapper.toDto(teamManager.addManager(name, employeeId));
    }

    @DeleteMapping("/teams/{name}/managers/{employeeId}")
    public TeamDto removeManager(@PathVariable String name, @PathVariable String employeeId) {
        return mapper.toDto(teamManager.removeManager(name, employeeId));
    }
}
