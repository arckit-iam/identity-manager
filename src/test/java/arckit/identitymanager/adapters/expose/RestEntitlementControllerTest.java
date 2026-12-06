// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.identitymanager.adapters.expose.TestJwtConfig.bearer;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.EntitlementTreatment;
import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.service.DriftManager;

@WebMvcTest(RestEntitlementController.class)
@ContextConfiguration(classes = {RestEntitlementController.class, SecurityConfig.class, TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestEntitlementControllerTest {

    private static final String BODY = """
            {"system":"ldap://L","name":"shadow-admins","treatment":"PRODUCT","product":"Compta"}""";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DriftManager drifts;

    private static ObservedEntitlement treated() {
        ObservedEntitlement group = new ObservedEntitlement();
        group.setSystem("ldap://L");
        group.setName("shadow-admins");
        group.setOrigin("external");
        group.setTreatment(EntitlementTreatment.PRODUCT);
        group.setProduct("Compta");
        group.setTreatedAt(OffsetDateTime.parse("2026-12-06T10:00:00Z"));
        group.setLastEventAt(OffsetDateTime.parse("2026-12-05T10:00:00Z"));
        return group;
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/entitlements")).andExpect(status().isUnauthorized());
    }

    @Test
    void anyReaderListsTheObservedGroups() throws Exception {
        when(drifts.getEntitlements()).thenReturn(List.of(treated()));

        for (String token : new String[] { "reader", "publisher", "admin" }) {
            mvc.perform(get("/entitlements").header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].system").value("ldap://L"))
                    .andExpect(jsonPath("$[0].name").value("shadow-admins"))
                    .andExpect(jsonPath("$[0].treatment").value("PRODUCT"))
                    .andExpect(jsonPath("$[0].product").value("Compta"));
        }
    }

    @Test
    void anUntreatedGroupHasNoTreatment() throws Exception {
        ObservedEntitlement group = new ObservedEntitlement();
        group.setSystem("ldap://L");
        group.setName("orphan");
        when(drifts.getEntitlements()).thenReturn(List.of(group));

        mvc.perform(get("/entitlements").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].treatment").doesNotExist());
    }

    @Test
    void aPublisherOrAnAdminTreatsAnOrphan() throws Exception {
        when(drifts.treat("ldap://L", "shadow-admins", EntitlementTreatment.PRODUCT, "Compta")).thenReturn(treated());

        for (String token : new String[] { "publisher", "admin" }) {
            mvc.perform(put("/entitlements/treatment").header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON).content(BODY))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.treatment").value("PRODUCT"))
                    .andExpect(jsonPath("$.product").value("Compta"));
        }
    }

    @Test
    void aReaderCannotTreatAnOrphan() throws Exception {
        mvc.perform(put("/entitlements/treatment").header("Authorization", bearer("reader"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/entitlements/treatment").header("Authorization", bearer("reader"))
                .param("system", "ldap://L").param("name", "shadow-admins"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(drifts);
    }

    @Test
    void anUnknownGroupIsReportedAsNotFound() throws Exception {
        when(drifts.treat(any(), any(), any(), any())).thenThrow(new NotFoundException("The group is unknown"));

        mvc.perform(put("/entitlements/treatment").header("Authorization", bearer("admin"))
                .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void cancelsATreatment() throws Exception {
        ObservedEntitlement group = new ObservedEntitlement();
        group.setSystem("ldap://L");
        group.setName("shadow-admins");
        when(drifts.untreat("ldap://L", "shadow-admins")).thenReturn(group);

        mvc.perform(delete("/entitlements/treatment").header("Authorization", bearer("publisher"))
                .param("system", "ldap://L").param("name", "shadow-admins"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("shadow-admins"))
                .andExpect(jsonPath("$.treatment").doesNotExist());

        verify(drifts).untreat("ldap://L", "shadow-admins");
    }
}
