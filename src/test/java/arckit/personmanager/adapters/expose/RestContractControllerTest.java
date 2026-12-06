// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static arckit.personmanager.adapters.expose.TestJwtConfig.bearer;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;

import arckit.personmanager.domain.exception.ContractConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.ContractType;
import arckit.personmanager.domain.model.Identity;
import arckit.personmanager.domain.model.MetadataField;
import arckit.personmanager.domain.model.MetadataType;
import arckit.personmanager.domain.service.ContractManager;
import arckit.personmanager.domain.service.IdentityManager;

@WebMvcTest(RestContractController.class)
@ContextConfiguration(classes = {RestContractController.class, DtoMapper.class, SecurityConfig.class,
        TestJwtConfig.class})
@Import(BusinessExceptionHandler.class)
class RestContractControllerTest {

    private static final String BODY =
            "{\"type\":\"contractor\",\"reference\":\"PO-2026-14\",\"source\":\"ACHATS\","
                    + "\"startDate\":\"2026-01-01\",\"endDate\":\"2026-12-31\","
                    + "\"metadata\":{\"company\":\"Acme\"}}";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ContractManager contracts;

    @MockitoBean
    private IdentityManager identities;

    private static Contract contract() {
        Contract contract = new Contract();
        contract.setId(5L);
        contract.setEmployeeId("I000001");
        contract.setReference("PO-2026-14");
        contract.setSource("ACHATS");
        contract.setType("contractor");
        contract.setStartDate(LocalDate.of(2026, 1, 1));
        contract.setMetadata(Map.of("company", "Acme"));
        return contract;
    }

    @Test
    void requiresAToken() throws Exception {
        mvc.perform(get("/contract-types")).andExpect(status().isUnauthorized());
        mvc.perform(get("/contracts")).andExpect(status().isUnauthorized());
    }

    @Test
    void readerListsTypesAndContracts() throws Exception {
        when(contracts.getContractTypes()).thenReturn(List.of(new ContractType("contractor",
                List.of(new MetadataField("company", MetadataType.STRING, true)))));
        when(contracts.getContracts(null, "contractor")).thenReturn(List.of(contract()));
        when(contracts.getContracts("I000001", null)).thenReturn(List.of(contract()));
        when(identities.getIdentity("I000001")).thenReturn(new Identity());

        mvc.perform(get("/contract-types").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("contractor"))
                .andExpect(jsonPath("$[0].metadata[0].required").value(true));
        mvc.perform(get("/contracts?type=contractor").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].identity").value("I000001"));
        mvc.perform(get("/persons/I000001/contracts").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].metadata.company").value("Acme"));
    }

    @Test
    void readerCannotWrite() throws Exception {
        mvc.perform(post("/persons/I000001/contracts").header("Authorization", bearer("reader"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/persons/I000001/contracts/5").header("Authorization", bearer("reader")))
                .andExpect(status().isForbidden());
    }

    @Test
    void publisherCreatesUpdatesAndDeletes() throws Exception {
        when(contracts.createContract(eq("I000001"), any())).thenReturn(contract());
        when(contracts.updateContract(eq("I000001"), eq(5L), any())).thenReturn(contract());

        mvc.perform(post("/persons/I000001/contracts").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.reference").value("PO-2026-14"))
                .andExpect(jsonPath("$.source").value("ACHATS"));
        mvc.perform(put("/persons/I000001/contracts/5").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(delete("/persons/I000001/contracts/5").header("Authorization", bearer("publisher")))
                .andExpect(status().isNoContent());

        ArgumentCaptor<ContractManager.ContractData> data = ArgumentCaptor.forClass(ContractManager.ContractData.class);
        verify(contracts).createContract(eq("I000001"), data.capture());
        assertEquals("PO-2026-14", data.getValue().reference());
        assertEquals("ACHATS", data.getValue().source());
        assertEquals("contractor", data.getValue().type());
        verify(contracts).deleteContract("I000001", 5L);
    }

    @Test
    void findsAContractByItsBusinessReference() throws Exception {
        when(contracts.findByReference("ACHATS", "PO-2026-14")).thenReturn(List.of(contract()));

        mvc.perform(get("/contracts?reference=PO-2026-14&source=ACHATS").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reference").value("PO-2026-14"));
        mvc.perform(get("/contracts?reference=unknown").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void withoutSourceTheReferenceIsSearchedInEverySource() throws Exception {
        when(contracts.getContracts(null, null)).thenReturn(List.of(contract()));

        mvc.perform(get("/contracts?reference=PO-2026-14").header("Authorization", bearer("reader")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].source").value("ACHATS"));
    }

    @Test
    void putOnTheContractsOfAPersonSynchronisesByBusinessReference() throws Exception {
        when(contracts.saveByReference(eq("I000001"), any()))
                .thenReturn(new ContractManager.SavedContract(contract(), true))
                .thenReturn(new ContractManager.SavedContract(contract(), false));

        mvc.perform(put("/persons/I000001/contracts").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").value("PO-2026-14"));
        mvc.perform(put("/persons/I000001/contracts").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isOk());
        mvc.perform(put("/persons/I000001/contracts").header("Authorization", bearer("reader"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void aDuplicatedReferenceOrAnOverlapIs409() throws Exception {
        when(contracts.createContract(any(), any())).thenThrow(new ContractConflictException("overlaps"));

        mvc.perform(post("/persons/I000001/contracts").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isConflict());
    }

    @Test
    void businessErrorsAreMappedToHttpStatuses() throws Exception {
        when(contracts.createContract(any(), any()))
                .thenThrow(new InvalidAccountException("bad"));
        when(identities.getIdentity("absent")).thenThrow(new NotFoundException("absent"));

        mvc.perform(post("/persons/I000001/contracts").header("Authorization", bearer("publisher"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/persons/absent/contracts").header("Authorization", bearer("publisher")))
                .andExpect(status().isNotFound());
    }
}