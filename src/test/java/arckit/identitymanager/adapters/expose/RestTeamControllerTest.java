// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.identitymanager.adapters.expose.TestJwtConfig.bearer;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.TeamConflictException;
import arckit.identitymanager.domain.model.Directory;
import arckit.identitymanager.domain.model.Team;
import arckit.identitymanager.domain.port.DirectoryCatalog;
import arckit.identitymanager.domain.service.TeamManager;

@WebMvcTest({ RestTeamController.class, RestDirectoryController.class })
@ContextConfiguration(classes = { RestTeamController.class, RestDirectoryController.class, DtoMapper.class,
        SecurityConfig.class, TestJwtConfig.class })
@Import(BusinessExceptionHandler.class)
class RestTeamControllerTest {

    private static final String BODY = "{\"name\":\"finance\",\"description\":\"Finance\",\"parent\":\"direction\"}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private TeamManager teams;

    @MockitoBean
    private DirectoryCatalog directories;

    private static Team team() {
        Team team = new Team();
        team.setName("finance");
        team.setDescription("Finance");
        team.setParent("direction");
        team.setManagers(List.of("I000002"));
        team.setMembers(List.of("I000001", "I000003"));
        return team;
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/teams")).andExpect(status().isUnauthorized());
        mvc.perform(get("/directories")).andExpect(status().isUnauthorized());
    }

    @Test
    void readersListAndReadTeams() throws Exception {
        when(teams.getTeams()).thenReturn(List.of(team()));
        when(teams.getTeam("finance")).thenReturn(team());
        when(teams.getTeamsOf("I000001")).thenReturn(List.of(team()));

        mvc.perform(get("/teams").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("finance"))
                .andExpect(jsonPath("$[0].parent").value("direction"))
                .andExpect(jsonPath("$[0].managers[0]").value("I000002"))
                .andExpect(jsonPath("$[0].members[1]").value("I000003"));
        mvc.perform(get("/teams/finance").header("Authorization", bearer("publisher")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Finance"));
        mvc.perform(get("/identities/I000001/teams").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("finance"));
    }

    @Test
    void unknownTeamIsNotFound() throws Exception {
        when(teams.getTeam("absent")).thenThrow(new NotFoundException("absent"));

        mvc.perform(get("/teams/absent").header("Authorization", bearer("reader"))).andExpect(status().isNotFound());
    }

    @Test
    void onlyAnAdminCanWrite() throws Exception {
        for (String token : new String[] { "reader", "publisher", "nobody" }) {
            mvc.perform(post("/teams").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
            mvc.perform(put("/teams/finance").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
            mvc.perform(delete("/teams/finance").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/teams/finance/members/I000001").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mvc.perform(delete("/teams/finance/managers/I000002").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verify(teams, never()).createTeam(any(), any(), any());
        verify(teams, never()).addMember(any(), any());
    }

    @Test
    void adminCreatesUpdatesAndDeletes() throws Exception {
        when(teams.createTeam("finance", "Finance", "direction")).thenReturn(team());
        when(teams.updateTeam("finance", "Finance", "direction")).thenReturn(team());

        mvc.perform(post("/teams").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("finance"));
        mvc.perform(put("/teams/finance").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk());
        mvc.perform(put("/teams/other").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isBadRequest());
        mvc.perform(delete("/teams/finance").header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());
        verify(teams).deleteTeam("finance");
    }

    @Test
    void errorsMapToTheRightStatus() throws Exception {
        when(teams.createTeam(any(), any(), any())).thenThrow(new TeamConflictException("exists"))
                .thenThrow(new InvalidAccountException("invalid"));

        mvc.perform(post("/teams").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isConflict());
        mvc.perform(post("/teams").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isBadRequest());
    }

    @Test
    void adminManagesMembersAndManagers() throws Exception {
        when(teams.addMember("finance", "I000001")).thenReturn(team());
        when(teams.removeMember("finance", "I000001")).thenReturn(team());
        when(teams.addManager("finance", "I000002")).thenReturn(team());
        when(teams.removeManager("finance", "I000002")).thenReturn(team());

        mvc.perform(put("/teams/finance/members/I000001").header("Authorization", bearer("admin")))
                .andExpect(status().isOk());
        mvc.perform(delete("/teams/finance/members/I000001").header("Authorization", bearer("admin")))
                .andExpect(status().isOk());
        mvc.perform(put("/teams/finance/managers/I000002").header("Authorization", bearer("admin")))
                .andExpect(status().isOk());
        mvc.perform(delete("/teams/finance/managers/I000002").header("Authorization", bearer("admin")))
                .andExpect(status().isOk());
        verify(teams).addMember("finance", "I000001");
        verify(teams).removeManager("finance", "I000002");
    }

    @Test
    void listsDirectoriesAndMarksThePrimaryOne() throws Exception {
        Directory ldap = new Directory("ldap://LDAP01", null, null);
        Directory ad = new Directory("ad://AD01", "Active Directory", null);
        when(directories.findAll()).thenReturn(List.of(ldap, ad));
        when(directories.defaultDirectory()).thenReturn(ldap);

        mvc.perform(get("/directories").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("ldap://LDAP01"))
                .andExpect(jsonPath("$[0].type").value("LDAP"))
                .andExpect(jsonPath("$[0].primary").value(true))
                .andExpect(jsonPath("$[1].label").value("Active Directory"))
                .andExpect(jsonPath("$[1].type").value("AD"))
                .andExpect(jsonPath("$[1].primary").value(false));
    }
}
