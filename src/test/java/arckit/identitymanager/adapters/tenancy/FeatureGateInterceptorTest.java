// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class FeatureGateInterceptorTest {

    @RestController
    @RequiresFeature("teams")
    static class TeamsStub {
        @GetMapping("/teams")
        String teams() {
            return "ok";
        }

        @GetMapping("/teams/special")
        @RequiresFeature("special")
        String special() {
            return "ok";
        }
    }

    @RestController
    static class OpenStub {
        @GetMapping("/open")
        String open() {
            return "ok";
        }
    }

    private final List<String> asked = new ArrayList<>();
    private MockMvc mvc;
    private boolean registryDown;

    @BeforeEach
    void setUp() {
        FeatureGateInterceptor gate = new FeatureGateInterceptor((company, feature) -> {
            asked.add(company + ":" + feature);
            if (registryDown) {
                throw new CompanyFeaturesUnavailableException("down", null);
            }
            return "acme".equals(company) && !"special".equals(feature);
        });
        mvc = MockMvcBuilders.standaloneSetup(new TeamsStub(), new OpenStub()).addInterceptors(gate).build();
    }

    @AfterEach
    void tearDown() {
        TenancyTestSupport.clear();
    }

    @Test
    void letsThroughACompanyThatHasTheFeature() throws Exception {
        TenancyTestSupport.authenticate("acme", "t");

        mvc.perform(get("/teams")).andExpect(status().isOk()).andExpect(content().string("ok"));
    }

    @Test
    void refusesACompanyWithoutTheFeature() throws Exception {
        TenancyTestSupport.authenticate("globex", "t");

        mvc.perform(get("/teams")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FEATURE_DISABLED"))
                .andExpect(jsonPath("$.feature").value("teams"));
    }

    @Test
    void theMethodAnnotationOverridesTheControllerOne() throws Exception {
        TenancyTestSupport.authenticate("acme", "t");

        mvc.perform(get("/teams/special")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.feature").value("special"));
    }

    @Test
    void ignoresRoutesWithoutRequirement() throws Exception {
        TenancyTestSupport.authenticate("globex", "t");

        mvc.perform(get("/open")).andExpect(status().isOk());

        org.junit.jupiter.api.Assertions.assertTrue(asked.isEmpty());
    }

    @Test
    void usesTheCompanyOfTheToken() throws Exception {
        TenancyTestSupport.authenticate("acme", "t");

        mvc.perform(get("/teams"));

        org.junit.jupiter.api.Assertions.assertEquals(List.of("acme:teams"), asked);
    }

    @Test
    void answers503WhenTheFeaturesCannotBeDetermined() throws Exception {
        TenancyTestSupport.authenticate("acme", "t");
        registryDown = true;

        mvc.perform(get("/teams")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("FEATURES_UNAVAILABLE"));
    }
}
