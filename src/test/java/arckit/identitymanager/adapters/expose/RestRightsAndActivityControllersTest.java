// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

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
import static arckit.identitymanager.adapters.expose.TestJwtConfig.bearer;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.RoleConflictException;
import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.model.AssignmentSource;
import arckit.identitymanager.domain.model.EffectiveRight;
import arckit.identitymanager.domain.service.ActivityManager;
import arckit.identitymanager.domain.service.RightsManager;

@WebMvcTest({RestActivityController.class, RestRightsController.class})
@ContextConfiguration(classes = {RestActivityController.class, RestRightsController.class, DtoMapper.class,
        SecurityConfig.class, TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestRightsAndActivityControllersTest {

    private static final String ACTIVITY = "{\"name\":\"build\",\"description\":\"Construire\","
            + "\"lines\":[{\"role\":\"dev\",\"accountType\":\"standard\"}]}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ActivityManager activities;

    @MockitoBean
    private RightsManager rights;

    private static Activity activity() {
        Activity activity = new Activity();
        activity.setName("build");
        activity.setDescription("Construire");
        activity.setLines(List.of(new ActivityLine("dev", "standard")));
        return activity;
    }

    private static Assignment assignment() {
        Assignment assignment = new Assignment();
        assignment.setId(11L);
        assignment.setEmployeeId("I000001");
        assignment.setContractId(5L);
        assignment.setSource(AssignmentSource.ACTIVITY);
        assignment.setActivity("build");
        assignment.setStartDate(LocalDate.of(2026, 1, 1));
        return assignment;
    }

    // --- Activités ---

    @Test
    void activitiesRequireAToken() throws Exception {
        mvc.perform(get("/activities")).andExpect(status().isUnauthorized());
        mvc.perform(get("/identities/I000001/rights")).andExpect(status().isUnauthorized());
    }

    @Test
    void readersListAndReadActivities() throws Exception {
        when(activities.getActivities()).thenReturn(List.of(activity()));
        when(activities.getActivity("build")).thenReturn(activity());
        when(activities.getActivity("absent")).thenThrow(new NotFoundException("The activity does not exist"));

        mvc.perform(get("/activities").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("build"))
                .andExpect(jsonPath("$[0].lines[0].role").value("dev"))
                .andExpect(jsonPath("$[0].lines[0].accountType").value("standard"));
        mvc.perform(get("/activities/build").header("Authorization", bearer("publisher")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Construire"));
        mvc.perform(get("/activities/absent").header("Authorization", bearer("reader")))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyAnAdminWritesActivities() throws Exception {
        for (String token : new String[] { "reader", "publisher", "nobody" }) {
            mvc.perform(post("/activities").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(ACTIVITY)).andExpect(status().isForbidden());
            mvc.perform(put("/activities/build").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(ACTIVITY)).andExpect(status().isForbidden());
            mvc.perform(delete("/activities/build").header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
        verify(activities, never()).createActivity(any(), any(), any());
    }

    @Test
    void anAdminCreatesUpdatesAndDeletesAnActivity() throws Exception {
        when(activities.createActivity(eq("build"), eq("Construire"),
                eq(List.of(new ActivityLine("dev", "standard"))))).thenReturn(activity());
        when(activities.updateActivity(eq("build"), eq("Construire"),
                eq(List.of(new ActivityLine("dev", "standard"))))).thenReturn(activity());

        mvc.perform(post("/activities").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(ACTIVITY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("build"));
        mvc.perform(put("/activities/build").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(ACTIVITY))
                .andExpect(status().isOk());
        mvc.perform(delete("/activities/build").header("Authorization", bearer("admin")))
                .andExpect(status().isNoContent());
        verify(activities).deleteActivity("build");
    }

    @Test
    void anActivityCannotBeRenamed() throws Exception {
        mvc.perform(put("/activities/other").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(ACTIVITY))
                .andExpect(status().isBadRequest());
        verify(activities, never()).updateActivity(any(), any(), any());
    }

    @Test
    void anAssignedActivityCannotBeDeleted() throws Exception {
        org.mockito.Mockito.doThrow(new RoleConflictException("assigned")).when(activities).deleteActivity("build");

        mvc.perform(delete("/activities/build").header("Authorization", bearer("admin")))
                .andExpect(status().isConflict());
    }

    // --- Assignations et droits ---

    @Test
    void readersSeeAssignmentsAndRights() throws Exception {
        EffectiveRight right = new EffectiveRight();
        right.setId(21L);
        right.setEmployeeId("I000001");
        right.setRole("dev");
        right.setAccountType("standard");
        right.setAccount("I000001");
        right.setStartDate(LocalDate.of(2026, 1, 1));
        when(rights.getAssignments("I000001")).thenReturn(List.of(assignment()));
        when(rights.getRights("I000001")).thenReturn(List.of(right));

        mvc.perform(get("/identities/I000001/assignments").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].source").value("ACTIVITY"))
                .andExpect(jsonPath("$[0].activity").value("build"))
                .andExpect(jsonPath("$[0].contractId").value(5));
        mvc.perform(get("/identities/I000001/rights").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].role").value("dev"))
                .andExpect(jsonPath("$[0].account").value("I000001"))
                .andExpect(jsonPath("$[0].startDate").value("2026-01-01"));
    }

    @Test
    void aReaderCannotAssign() throws Exception {
        mvc.perform(post("/identities/I000001/assignments").header("Authorization", bearer("reader"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"contractId\":5,\"activity\":\"build\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aPublisherAssignsAnActivity() throws Exception {
        when(rights.assignActivity("I000001", 5L, "build", LocalDate.of(2026, 1, 1), null))
                .thenReturn(assignment());

        mvc.perform(post("/identities/I000001/assignments").header("Authorization", bearer("publisher"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contractId\":5,\"activity\":\"build\",\"startDate\":\"2026-01-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(11));
    }

    @Test
    void anAdminAssignsADirectRoleWithAReason() throws Exception {
        Assignment direct = assignment();
        direct.setSource(AssignmentSource.DIRECT);
        direct.setActivity(null);
        direct.setRole("ops");
        direct.setAccountType("admin");
        direct.setReason("dépannage");
        when(rights.assignRole("I000001", 5L, "ops", "admin", "dépannage", null, null)).thenReturn(direct);

        mvc.perform(post("/identities/I000001/assignments").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contractId\":5,\"role\":\"ops\",\"accountType\":\"admin\",\"reason\":\"dépannage\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("DIRECT"))
                .andExpect(jsonPath("$.reason").value("dépannage"));
    }

    @Test
    void rejectsAnIncompleteAssignmentRequest() throws Exception {
        String[] bodies = {
                "{\"activity\":\"build\"}",
                "{\"contractId\":5}",
                "{\"contractId\":5,\"activity\":\"build\",\"role\":\"ops\"}",
                "{\"contractId\":5,\"activity\":\" \",\"role\":\" \"}" };
        for (String body : bodies) {
            mvc.perform(post("/identities/I000001/assignments").header("Authorization", bearer("admin"))
                    .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        }
        verify(rights, never()).assignActivity(any(), any(), any(), any(), any());
    }

    @Test
    void updatesAndRemovesAnAssignment() throws Exception {
        when(rights.updateAssignmentDates("I000001", 11L, null, LocalDate.of(2026, 6, 30)))
                .thenReturn(assignment());

        mvc.perform(put("/identities/I000001/assignments/11").header("Authorization", bearer("publisher"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"endDate\":\"2026-06-30\"}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/identities/I000001/assignments/11").header("Authorization", bearer("publisher")))
                .andExpect(status().isNoContent());
        verify(rights).removeAssignment("I000001", 11L);
        mvc.perform(delete("/identities/I000001/assignments/11").header("Authorization", bearer("reader")))
                .andExpect(status().isForbidden());
    }
}
