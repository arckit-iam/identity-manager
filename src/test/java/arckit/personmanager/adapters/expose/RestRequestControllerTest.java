// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import static arckit.personmanager.adapters.expose.TestJwtConfig.bearer;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.exception.RequestConflictException;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.ValidationLevel;
import arckit.personmanager.domain.service.RequestManager;

@WebMvcTest(RestRequestController.class)
@ContextConfiguration(classes = {RestRequestController.class, DtoMapper.class, SecurityConfig.class,
        TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestRequestControllerTest {

    private static final String BODY = "{\"employeeId\":\"I000001\",\"role\":\"compta\",\"reason\":\"mission\","
            + "\"drift\":{\"system\":\"ldap://L\",\"entitlement\":\"compta-lecture\",\"member\":\"uid=alice\"}}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RequestManager requests;

    private static RightRequest request() {
        RightRequest request = new RightRequest();
        request.setId(7L);
        request.setEmployeeId("I000001");
        request.setRole("compta");
        request.setStatus(RequestStatus.PENDING);
        request.setLevels(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.ADMIN));
        request.setDriftSystem("ldap://L");
        request.setDriftEntitlement("compta-lecture");
        request.setDriftMember("uid=alice");
        return request;
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/requests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void anyAuthenticatedCallerSeesHisProfile() throws Exception {
        when(requests.profile(any())).thenReturn(new CallerProfile("alice", "I000001", List.of("Compta"),
                List.of("I000002")));

        mvc.perform(get("/me").header("Authorization", bearer("nobody")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeId").value("I000001"))
                .andExpect(jsonPath("$.managedTeams[0]").value("Compta"))
                .andExpect(jsonPath("$.managedPeople[0]").value("I000002"));
    }

    @Test
    void listsTheRequestsWithTheirCurrentLevelAndDrift() throws Exception {
        when(requests.getRequests(any(), eq(RequestStatus.PENDING))).thenReturn(List.of(request()));

        mvc.perform(get("/requests").param("status", "pending").header("Authorization", bearer("nobody")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].currentLevel").value("TEAM_MANAGER"))
                .andExpect(jsonPath("$[0].levels[1]").value("ADMIN"))
                .andExpect(jsonPath("$[0].drift.member").value("uid=alice"));
    }

    @Test
    void anyAuthenticatedCallerReadsTheRequestableCatalogue() throws Exception {
        when(requests.requestables()).thenReturn(List.of(new RequestManager.Requestable("ROLE", "compta", "Compta",
                "STANDARD", null, List.of("standard"), List.of(ValidationLevel.TEAM_MANAGER))));

        mvc.perform(get("/requestable")).andExpect(status().isUnauthorized());
        mvc.perform(get("/requestable").header("Authorization", bearer("nobody")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].kind").value("ROLE"))
                .andExpect(jsonPath("$[0].accountTypes[0]").value("standard"))
                .andExpect(jsonPath("$[0].validationLevels[0]").value("TEAM_MANAGER"));
    }

    @Test
    void listsTheContractsToChooseFromForARequest() throws Exception {
        Contract contract = new Contract();
        contract.setId(5L);
        contract.setEmployeeId("I000001");
        contract.setReference("HR-2026-77");
        contract.setSource("RH");
        contract.setType("employee");
        when(requests.contractsFor(any(), eq("I000001"))).thenReturn(List.of(contract));
        when(requests.contractsFor(any(), eq("other"))).thenThrow(new NotAllowedException("no"));

        mvc.perform(get("/requests/contracts").param("employeeId", "I000001"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/requests/contracts").param("employeeId", "I000001")
                        .header("Authorization", bearer("nobody")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].reference").value("HR-2026-77"))
                .andExpect(jsonPath("$[0].source").value("RH"));
        mvc.perform(get("/requests/contracts").param("employeeId", "other")
                        .header("Authorization", bearer("nobody")))
                .andExpect(status().isForbidden());
    }

    @Test
    void anUnknownStatusIsRefused() throws Exception {
        mvc.perform(get("/requests").param("status", "bogus").header("Authorization", bearer("admin")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createsARequestForADrift() throws Exception {
        when(requests.create(any(), any())).thenReturn(request());

        mvc.perform(post("/requests").header("Authorization", bearer("nobody"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7));

        verify(requests).create(any(), eq(new RequestManager.NewRequest("I000001", null, null, "compta", null,
                "mission", null, null, "ldap://L", "compta-lecture", "uid=alice")));
    }

    @Test
    void decisionsGoThroughTheService() throws Exception {
        when(requests.approve(any(), eq(7L), eq("ok"))).thenReturn(request());
        when(requests.reject(any(), eq(7L), eq("non"))).thenReturn(request());
        when(requests.cancel(any(), eq(7L))).thenReturn(request());

        mvc.perform(post("/requests/7/approval").header("Authorization", bearer("nobody"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"ok\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/requests/7/rejection").header("Authorization", bearer("nobody"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"comment\":\"non\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/requests/7/cancellation").header("Authorization", bearer("nobody")))
                .andExpect(status().isOk());
    }

    @Test
    void serviceRefusalsMapToTheRightStatus() throws Exception {
        when(requests.approve(any(), eq(7L), any())).thenThrow(new NotAllowedException("no"))
                .thenThrow(new RequestConflictException("done"));

        mvc.perform(post("/requests/7/approval").header("Authorization", bearer("nobody")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/requests/7/approval").header("Authorization", bearer("nobody")))
                .andExpect(status().isConflict());
    }
}
