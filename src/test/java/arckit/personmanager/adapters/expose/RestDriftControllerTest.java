// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.personmanager.adapters.expose.TestJwtConfig.bearer;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.model.DriftKind;
import arckit.personmanager.domain.model.ObservedMembership;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.service.DriftManager;
import arckit.personmanager.domain.service.RequestManager;

@WebMvcTest(RestDriftController.class)
@ContextConfiguration(classes = {RestDriftController.class, SecurityConfig.class, TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestDriftControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DriftManager drifts;

    @MockitoBean
    private RequestManager requests;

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

    private static Drift drift(String employeeId) {
        return new Drift(DriftKind.UNJUSTIFIED_MEMBERSHIP, "ldap://L", "compta-lecture", "uid=" + employeeId,
                "alice", employeeId, List.of("compta"), "external", OffsetDateTime.parse("2026-12-06T10:00:00Z"));
    }

    @Test
    void aPendingRequestIsShownOnItsDrift() throws Exception {
        when(drifts.getDrifts()).thenReturn(List.of(drift("I000001")));
        RightRequest pending = new RightRequest();
        pending.setId(9L);
        when(requests.findPendingForDrift("ldap://L", "compta-lecture", "uid=I000001"))
                .thenReturn(Optional.of(pending));

        mvc.perform(get("/drifts").header("Authorization", bearer("reader")))
                .andExpect(jsonPath("$[0].requestId").value(9));
    }

    @Test
    void aManagerSeesOnlyTheDriftsOfHisPeople() throws Exception {
        when(drifts.getDrifts()).thenReturn(List.of(drift("I000001"), drift("I000002")));
        when(requests.profile(any())).thenReturn(new CallerProfile("alice", "I000009", List.of("Compta"),
                List.of("I000002")));

        mvc.perform(get("/me/drifts").header("Authorization", bearer("nobody")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].employeeId").value("I000002"));
    }

    @Test
    void anyAuthenticatedCallerAsksForARemovalAndTheServiceDecides() throws Exception {
        mvc.perform(post("/drifts/removal").header("Authorization", bearer("nobody"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"system\":\"ldap://L\",\"entitlement\":\"compta-lecture\",\"member\":\"uid=alice\"}"))
                .andExpect(status().isAccepted());

        verify(drifts).removeMembership(any(), eq("ldap://L"), eq("compta-lecture"), eq("uid=alice"));
    }

    @Test
    void acceptsAnExceptionWithItsReason() throws Exception {
        ObservedMembership accepted = new ObservedMembership();
        accepted.setSystem("ldap://L");
        accepted.setEntitlement("compta-lecture");
        accepted.setMember("uid=alice");
        accepted.setExceptionReason("audit");
        when(drifts.acceptException(any(), eq("ldap://L"), eq("compta-lecture"), eq("uid=alice"), eq("audit")))
                .thenReturn(accepted);
        when(drifts.getExceptions()).thenReturn(List.of(accepted));

        mvc.perform(post("/drifts/exception").header("Authorization", bearer("publisher"))
                .contentType(MediaType.APPLICATION_JSON).content(
                        "{\"system\":\"ldap://L\",\"entitlement\":\"compta-lecture\",\"member\":\"uid=alice\","
                                + "\"reason\":\"audit\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("audit"));
        mvc.perform(get("/drifts/exceptions").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].member").value("uid=alice"));
    }

    @Test
    void aServiceRefusalIsForbidden() throws Exception {
        when(drifts.acceptException(any(), any(), any(), any(), any())).thenThrow(new NotAllowedException("no"));

        mvc.perform(post("/drifts/exception").header("Authorization", bearer("nobody"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAPublisherRevokesAnException() throws Exception {
        mvc.perform(delete("/drifts/exception").param("system", "ldap://L").param("entitlement", "g")
                .param("member", "m").header("Authorization", bearer("reader"))).andExpect(status().isForbidden());
        mvc.perform(delete("/drifts/exception").param("system", "ldap://L").param("entitlement", "g")
                .param("member", "m").header("Authorization", bearer("publisher"))).andExpect(status().isNoContent());
    }
}
