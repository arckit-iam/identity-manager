// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.personmanager.adapters.expose.TestJwtConfig.bearer;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.exception.RoleConflictException;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.Scope;
import arckit.personmanager.domain.service.RoleManager;

@WebMvcTest(RestRoleController.class)
@ContextConfiguration(classes = {RestRoleController.class, DtoMapper.class, SecurityConfig.class,
        TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestRoleControllerTest {

    private static final String BODY = "{\"name\":\"admin\",\"description\":\"Administrateur ARC\","
            + "\"scope\":\"TIER0\",\"entitlements\":[{\"system\":\"ad://DC01\",\"name\":\"arc-admins\"}]}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RoleManager roles;

    private static Role role() {
        Role role = new Role();
        role.setName("admin");
        role.setDescription("Administrateur ARC");
        role.setScope(Scope.TIER0);
        role.setEntitlements(List.of(new EntitlementRef("ad://DC01", "arc-admins")));
        return role;
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/roles")).andExpect(status().isUnauthorized());
        mvc.perform(get("/roles/admin")).andExpect(status().isUnauthorized());
    }

    @Test
    void readerAndPublisherListAndReadRoles() throws Exception {
        when(roles.getRoles()).thenReturn(List.of(role()));
        when(roles.getRole("admin")).thenReturn(role());

        mvc.perform(get("/roles").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("admin"))
                .andExpect(jsonPath("$[0].scope").value("TIER0"))
                .andExpect(jsonPath("$[0].entitlements[0].system").value("ad://DC01"))
                .andExpect(jsonPath("$[0].entitlements[0].name").value("arc-admins"));
        mvc.perform(get("/roles/admin").header("Authorization", bearer("publisher")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Administrateur ARC"));
    }

    @Test
    void unknownRoleIsNotFound() throws Exception {
        when(roles.getRole("absent")).thenThrow(new NotFoundException("The role does not exist: absent"));

        mvc.perform(get("/roles/absent").header("Authorization", bearer("reader")))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyAnAdminCanWrite() throws Exception {
        for (String token : new String[] { "reader", "publisher", "nobody" }) {
            mvc.perform(post("/roles").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
            mvc.perform(put("/roles/admin").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isForbidden());
            mvc.perform(delete("/roles/admin").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verify(roles, never()).createRole(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void adminCreatesARole() throws Exception {
        when(roles.createRole(eq("admin"), eq("Administrateur ARC"), eq("TIER0"),
                eq(List.of(new EntitlementRef("ad://DC01", "arc-admins"))), any(), any(), any())).thenReturn(role());

        mvc.perform(post("/roles").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("admin"));
    }

    @Test
    void creationErrorsMapToTheRightStatus() throws Exception {
        when(roles.createRole(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new RoleConflictException("exists"))
                .thenThrow(new InvalidAccountException("invalid"));

        mvc.perform(post("/roles").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isConflict());
        mvc.perform(post("/roles").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isBadRequest());
    }

    @Test
    void adminUpdatesARoleWithoutRenamingIt() throws Exception {
        when(roles.getRole("admin")).thenReturn(role());
        when(roles.updateRole(eq("admin"), any(), eq("TIER0"), any(), any(), any(), any())).thenReturn(role());

        mvc.perform(put("/roles/admin").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isOk());
        mvc.perform(put("/roles/other").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY)).andExpect(status().isBadRequest());
        mvc.perform(put("/roles/admin").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"scope\":\"TIER0\",\"entitlements\":[{\"system\":\"ad://DC01\",\"name\":\"arc-admins\"}]}"))
                .andExpect(status().isOk());
    }

    @Test
    void adminDeletesARole() throws Exception {
        mvc.perform(delete("/roles/admin").header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());

        verify(roles).deleteRole("admin");
    }
}
