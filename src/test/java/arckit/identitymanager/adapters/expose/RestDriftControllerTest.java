// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.identitymanager.adapters.expose.TestJwtConfig.bearer;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import arckit.identitymanager.domain.model.Drift;
import arckit.identitymanager.domain.model.DriftKind;
import arckit.identitymanager.domain.service.DriftManager;

@WebMvcTest(RestDriftController.class)
@ContextConfiguration(classes = {RestDriftController.class, SecurityConfig.class, TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestDriftControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DriftManager drifts;

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/drifts")).andExpect(status().isUnauthorized());
    }

    @Test
    void anyReaderListsTheDrifts() throws Exception {
        when(drifts.getDrifts()).thenReturn(List.of(new Drift(DriftKind.UNJUSTIFIED_MEMBERSHIP, "ldap://L",
                "compta-lecture", "uid=alice,ou=people", "alice", "I000001", List.of("compta"), "external",
                OffsetDateTime.parse("2026-12-06T10:00:00Z"))));

        for (String token : new String[] { "reader", "publisher", "admin" }) {
            mvc.perform(get("/drifts").header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].kind").value("UNJUSTIFIED_MEMBERSHIP"))
                    .andExpect(jsonPath("$[0].entitlement").value("compta-lecture"))
                    .andExpect(jsonPath("$[0].account").value("alice"))
                    .andExpect(jsonPath("$[0].employeeId").value("I000001"))
                    .andExpect(jsonPath("$[0].roles[0]").value("compta"))
                    .andExpect(jsonPath("$[0].origin").value("external"));
        }
    }

    @Test
    void aCallerWithoutAnArcRoleIsRefused() throws Exception {
        mvc.perform(get("/drifts").header("Authorization", bearer("nobody"))).andExpect(status().isForbidden());
    }

    @Test
    void driftsAreReadOnly() throws Exception {
        mvc.perform(post("/drifts").header("Authorization", bearer("admin"))).andExpect(status().isForbidden());
    }
}
