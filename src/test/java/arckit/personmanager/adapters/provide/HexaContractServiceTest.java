// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.exception.ContractConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.ContractType;
import arckit.personmanager.domain.model.MetadataField;
import arckit.personmanager.domain.model.MetadataType;
import arckit.personmanager.domain.port.ContractProvider;
import arckit.personmanager.domain.port.ContractTypeCatalog;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.service.ContractManager.ContractData;
import arckit.personmanager.domain.service.RightsManager;

class HexaContractServiceTest {

    private static final LocalDate START = LocalDate.of(2026, 1, 1);
    private static final Map<String, Object> ACME = Map.of("company", "Acme");

    private ContractProvider contracts;
    private IdentityProvider identities;
    private ContractTypeCatalog catalog;
    private RightsManager rights;
    private HexaContractService service;

    @BeforeEach
    void setUp() {
        contracts = mock(ContractProvider.class);
        identities = mock(IdentityProvider.class);
        catalog = mock(ContractTypeCatalog.class);
        rights = mock(RightsManager.class);
        service = new HexaContractService(contracts, identities, catalog, rights);
        ContractType contractor = new ContractType("contractor",
                List.of(new MetadataField("company", MetadataType.STRING, true)));
        when(catalog.findAll()).thenReturn(List.of(contractor));
        when(catalog.findByName("contractor")).thenReturn(Optional.of(contractor));
        when(identities.existsByEmployeeId("I000001")).thenReturn(true);
        when(contracts.save(any(Contract.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static Contract stored(Long id, String employeeId) {
        Contract contract = new Contract();
        contract.setId(id);
        contract.setEmployeeId(employeeId);
        contract.setReference("CT-" + id);
        contract.setType("contractor");
        contract.setStartDate(START);
        return contract;
    }

    private static ContractData data(String type, String reference, String source, LocalDate start, LocalDate end,
            Map<String, Object> metadata) {
        return new ContractData(type, reference, source, start, end, metadata);
    }

    /** Données d'un contrat « contractor » dont la référence est sans importance pour le test. */
    private static ContractData contractor(LocalDate start, LocalDate end) {
        return data("contractor", "REF-" + start + "-" + end, null, start, end, ACME);
    }

    @Test
    void exposesTheConfiguredTypesAndFiltersTheContracts() {
        when(contracts.findAll("I000001", "contractor")).thenReturn(List.of(stored(1L, "I000001")));

        assertEquals("contractor", service.getContractTypes().get(0).name());
        assertEquals(1, service.getContracts("I000001", "contractor").size());
    }

    @Test
    void createsAContractForAnExistingIdentity() {
        Contract created = service.createContract("I000001", data("contractor", "HR-1", "RH", START, null, ACME));

        assertEquals("I000001", created.getEmployeeId());
        assertEquals("contractor", created.getType());
        assertEquals("HR-1", created.getReference());
        assertEquals("RH", created.getSource());
        assertEquals("Acme", created.getMetadata().get("company"));
        assertNotNull(created.getCreatedAt());
    }

    @Test
    void createRejectsAnUnknownIdentityTypeOrInvalidContent() {
        assertThrows(NotFoundException.class,
                () -> service.createContract("absent", data("contractor", "R", null, START, null, ACME)));
        assertThrows(InvalidAccountException.class,
                () -> service.createContract("I000001", data("unknown", "R", null, START, null, Map.of())));
        assertThrows(InvalidAccountException.class,
                () -> service.createContract("I000001", data("contractor", "R", null, null, null, ACME)));
        assertThrows(InvalidAccountException.class, () -> service.createContract("I000001",
                data("contractor", "R", null, START, START.minusDays(1), ACME)));
        assertThrows(InvalidAccountException.class,
                () -> service.createContract("I000001", data("contractor", "R", null, START, null, Map.of())));
        verify(contracts, never()).save(any());
    }

    @Test
    void theBusinessReferenceIsRequiredTrimmedAndBounded() {
        assertThrows(InvalidAccountException.class,
                () -> service.createContract("I000001", data("contractor", null, null, START, null, ACME)));
        assertThrows(InvalidAccountException.class,
                () -> service.createContract("I000001", data("contractor", "  ", null, START, null, ACME)));
        assertThrows(InvalidAccountException.class, () -> service.createContract("I000001",
                data("contractor", "x".repeat(101), null, START, null, ACME)));
        assertThrows(InvalidAccountException.class, () -> service.createContract("I000001",
                data("contractor", "R", "s".repeat(101), START, null, ACME)));
        verify(contracts, never()).save(any());

        Contract created = service.createContract("I000001", data("contractor", "  HR-9  ", " ", START, null, ACME));
        assertEquals("HR-9", created.getReference());
        assertNull(created.getSource());
    }

    @Test
    void aReferenceAlreadyUsedBySameSourceIs409ButAnotherSourceIsFine() {
        when(contracts.findByReference("RH", "HR-1")).thenReturn(Optional.of(stored(1L, "I000002")));

        assertThrows(ContractConflictException.class,
                () -> service.createContract("I000001", data("contractor", "HR-1", "RH", START, null, ACME)));
        verify(contracts, never()).save(any());

        assertEquals("ACHATS",
                service.createContract("I000001", data("contractor", "HR-1", "ACHATS", START, null, ACME)).getSource());
        assertNull(service.createContract("I000001", data("contractor", "HR-1", null, START.plusYears(5), null, ACME))
                .getSource());
    }

    @Test
    void findsContractsByTheirBusinessReference() {
        Contract contract = stored(4L, "I000001");
        contract.setReference("HR-1");
        contract.setSource("RH");
        when(contracts.findByReference("RH", "HR-1")).thenReturn(Optional.of(contract));

        assertEquals(1, service.findByReference("RH", " HR-1 ").size());
        assertTrue(service.findByReference("ACHATS", "HR-1").isEmpty());
        assertTrue(service.findByReference("RH", " ").isEmpty());
    }

    @Test
    void updatingKeepsTheSameContractToProlongOrShortenIt() {
        Contract existing = stored(5L, "I000001");
        existing.setReference("HR-1");
        existing.setSource("RH");
        when(contracts.findById(5L)).thenReturn(Optional.of(existing));

        // prolongation : memes reference et source, nouvelle fin
        Contract prolonged = service.updateContract("I000001", 5L,
                data("contractor", "HR-1", "RH", START, START.plusYears(1), Map.of("company", "Globex")));
        assertEquals(START.plusYears(1), prolonged.getEndDate());
        assertEquals("Globex", prolonged.getMetadata().get("company"));
        assertEquals("HR-1", prolonged.getReference());
        // raccourcissement, sans repeter la reference
        Contract shortened = service.updateContract("I000001", 5L,
                data("contractor", null, null, START, START.plusMonths(2), ACME));
        assertEquals(START.plusMonths(2), shortened.getEndDate());
        assertEquals("HR-1", shortened.getReference());
        assertEquals("RH", shortened.getSource());
        verify(rights, org.mockito.Mockito.times(2)).reconcile("I000001");
    }

    @Test
    void theReferenceAndTheSourceCannotChangeOnUpdate() {
        Contract existing = stored(5L, "I000001");
        existing.setReference("HR-1");
        existing.setSource("RH");
        when(contracts.findById(5L)).thenReturn(Optional.of(existing));

        assertThrows(InvalidAccountException.class, () -> service.updateContract("I000001", 5L,
                data("contractor", "HR-2", "RH", START, null, ACME)));
        assertThrows(InvalidAccountException.class, () -> service.updateContract("I000001", 5L,
                data("contractor", "HR-1", "ACHATS", START, null, ACME)));
        verify(contracts, never()).save(any());
    }

    @Test
    void saveByReferenceCreatesThenUpdatesTheSameContract() {
        ContractType type = catalog.findByName("contractor").orElseThrow();
        Contract existing = stored(5L, "I000001");
        existing.setReference("HR-1");
        existing.setSource("RH");
        when(contracts.findById(5L)).thenReturn(Optional.of(existing));

        // inconnue : creation
        var created = service.saveByReference("I000001", data(type.name(), "HR-1", "RH", START, null, ACME));
        assertTrue(created.created());
        assertEquals("HR-1", created.contract().getReference());

        // connue : le meme contrat est mis a jour
        when(contracts.findByReference("RH", "HR-1")).thenReturn(Optional.of(existing));
        var updated = service.saveByReference("I000001", data("contractor", "HR-1", "RH", START, START.plusYears(1), ACME));
        assertEquals(false, updated.created());
        assertEquals(5L, updated.contract().getId());
        assertEquals(START.plusYears(1), updated.contract().getEndDate());
    }

    @Test
    void saveByReferenceRequiresAReferenceAndKnowsItsOwner() {
        Contract other = stored(7L, "I000002");
        other.setReference("HR-2");
        when(contracts.findByReference(null, "HR-2")).thenReturn(Optional.of(other));

        assertThrows(InvalidAccountException.class,
                () -> service.saveByReference("I000001", data("contractor", " ", null, START, null, ACME)));
        assertThrows(ContractConflictException.class,
                () -> service.saveByReference("I000001", data("contractor", "HR-2", null, START, null, ACME)));
        assertThrows(NotFoundException.class,
                () -> service.saveByReference("absent", data("contractor", "HR-3", null, START, null, ACME)));
        verify(contracts, never()).save(any());
    }

    @Test
    void aContractOfAnotherIdentityOrAbsentIs404() {
        when(contracts.findById(5L)).thenReturn(Optional.of(stored(5L, "I000002")));

        assertThrows(NotFoundException.class, () -> service.updateContract("I000001", 5L,
                data("contractor", null, null, START, null, Map.of("company", "x"))));
        assertThrows(NotFoundException.class, () -> service.deleteContract("I000001", 5L));
        assertThrows(NotFoundException.class, () -> service.deleteContract("I000001", 9L));
        assertThrows(NotFoundException.class, () -> service.deleteContract("absent", 5L));
    }

    private static Contract existing(Long id, LocalDate start, LocalDate end) {
        Contract contract = stored(id, "I000001");
        contract.setStartDate(start);
        contract.setEndDate(end);
        return contract;
    }

    private void createContractor(LocalDate start, LocalDate end) {
        service.createContract("I000001", contractor(start, end));
    }

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    /** Existant : du 1er mars au 30 juin 2026. */
    private void existingMarchToJune() {
        when(contracts.findAll("I000001", "contractor")).thenReturn(List.of(existing(1L, d(3, 1), d(6, 30))));
    }

    @Test
    void rejectsAnIdenticalPeriodOfTheSameType() {
        existingMarchToJune();

        assertThrows(ContractConflictException.class, () -> createContractor(d(3, 1), d(6, 30)));
        verify(contracts, never()).save(any());
    }

    @Test
    void theOverlapMessageNamesTheContractInTheWay() {
        existingMarchToJune();

        ContractConflictException error = assertThrows(ContractConflictException.class,
                () -> createContractor(d(3, 1), d(6, 30)));
        assertTrue(error.getMessage().contains("CT-1"));
    }

    @Test
    void rejectsAPeriodNestedInOrContainingAnotherOfTheSameType() {
        existingMarchToJune();

        assertThrows(ContractConflictException.class, () -> createContractor(d(4, 1), d(5, 1)));
        assertThrows(ContractConflictException.class, () -> createContractor(d(1, 1), d(12, 31)));
    }

    @Test
    void rejectsAStaggeredOverlapOnEitherSide() {
        existingMarchToJune();

        // en biseau : debute avant et finit pendant, ou debute pendant et finit apres
        assertThrows(ContractConflictException.class, () -> createContractor(d(1, 1), d(3, 15)));
        assertThrows(ContractConflictException.class, () -> createContractor(d(6, 15), d(9, 30)));
    }

    @Test
    void rejectsPeriodsTouchingOnTheSameDay() {
        existingMarchToJune();

        assertThrows(ContractConflictException.class, () -> createContractor(d(1, 1), d(3, 1)));
        assertThrows(ContractConflictException.class, () -> createContractor(d(6, 30), d(9, 30)));
    }

    @Test
    void rejectsAnyPeriodReachingAnOpenEndedContract() {
        when(contracts.findAll("I000001", "contractor")).thenReturn(List.of(existing(1L, d(3, 1), null)));

        assertThrows(ContractConflictException.class, () -> createContractor(d(9, 1), null));
        assertThrows(ContractConflictException.class, () -> createContractor(d(9, 1), d(9, 30)));
        assertThrows(ContractConflictException.class, () -> createContractor(d(1, 1), d(3, 1)));
        createContractor(d(1, 1), d(2, 28));
    }

    @Test
    void anOpenEndedNewContractConflictsWithALaterOne() {
        existingMarchToJune();

        assertThrows(ContractConflictException.class, () -> createContractor(d(1, 1), null));
        createContractor(d(7, 1), null);
    }

    @Test
    void allowsAdjacentPeriodsAndOtherTypesOrIdentities() {
        existingMarchToJune();

        createContractor(d(1, 1), d(2, 28));
        createContractor(d(7, 1), d(12, 31));

        // meme periode mais autre type : le service ne consulte que le type demande
        ContractType intern = new ContractType("intern", List.of());
        when(catalog.findByName("intern")).thenReturn(Optional.of(intern));
        assertEquals("intern", service.createContract("I000001",
                data("intern", "STG-1", null, d(3, 1), d(6, 30), Map.of())).getType());
    }

    @Test
    void updateIgnoresTheContractItselfButNotTheOthers() {
        Contract self = existing(5L, d(3, 1), d(6, 30));
        Contract other = existing(6L, d(9, 1), d(12, 31));
        when(contracts.findById(5L)).thenReturn(Optional.of(self));
        when(contracts.findAll("I000001", "contractor")).thenReturn(List.of(self, other));

        // etendre son propre contrat sans toucher l'autre : accepte
        service.updateContract("I000001", 5L, data("contractor", null, null, d(2, 1), d(8, 31), ACME));
        // l'etendre jusqu'a mordre sur l'autre : refuse
        assertThrows(ContractConflictException.class, () -> service.updateContract("I000001", 5L,
                data("contractor", null, null, d(2, 1), d(9, 1), ACME)));
    }

    @Test
    void overlapsIsSymmetric() {
        LocalDate[][] cases = {
                { d(3, 1), d(6, 30), d(3, 1), d(6, 30) }, { d(3, 1), d(6, 30), d(4, 1), d(5, 1) },
                { d(3, 1), d(6, 30), d(1, 1), d(3, 15) }, { d(3, 1), d(6, 30), d(6, 15), null },
                { d(3, 1), d(6, 30), d(1, 1), d(2, 28) }, { d(3, 1), d(6, 30), d(7, 1), null },
                { d(3, 1), null, d(1, 1), null } };
        boolean[] expected = { true, true, true, true, false, false, true };
        for (int i = 0; i < cases.length; i++) {
            LocalDate[] c = cases[i];
            assertEquals(expected[i], Contract.overlaps(c[0], c[1], c[2], c[3]), "case " + i);
            assertEquals(expected[i], Contract.overlaps(c[2], c[3], c[0], c[1]), "reversed case " + i);
        }
    }

    @Test
    void deletesTheContractOfTheIdentity() {
        when(contracts.findById(5L)).thenReturn(Optional.of(stored(5L, "I000001")));

        service.deleteContract("I000001", 5L);

        verify(contracts).deleteById(5L);
        verify(rights).reconcile("I000001");
    }
}
