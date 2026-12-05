// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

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
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.model.AssignmentSource;
import arckit.identitymanager.domain.model.EffectiveRight;

class JpaRightsProvidersTest {

    private JpaIdentityRepository identities;
    private IdentityEntity identity;

    @BeforeEach
    void setUp() {
        identities = mock(JpaIdentityRepository.class);
        identity = new IdentityEntity();
        identity.setId(7L);
        identity.setEmployeeId("I000001");
        when(identities.findByEmployeeId("I000001")).thenReturn(Optional.of(identity));
        when(identities.findById(7L)).thenReturn(Optional.of(identity));
    }

    // --- Activités ---

    private ActivityEntity activityEntity() {
        ActivityEntity entity = new ActivityEntity();
        entity.setId(3L);
        entity.setName("build");
        entity.getLines().add(new ActivityLineEmbeddable("ops", "admin"));
        entity.getLines().add(new ActivityLineEmbeddable("dev", "standard"));
        entity.setCreatedAt(OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        return entity;
    }

    @Test
    void activitiesAreSavedAndReadBackWithSortedLines() {
        JpaActivityRepository repository = mock(JpaActivityRepository.class);
        JpaActivityProvider provider = new JpaActivityProvider(repository);
        when(repository.saveAndFlush(any(ActivityEntity.class))).thenAnswer(i -> i.getArgument(0));
        Activity activity = new Activity();
        activity.setName("build");
        activity.setDescription("Construire");
        activity.setLines(List.of(new ActivityLine("ops", "admin"), new ActivityLine("dev", "standard")));

        Activity saved = provider.save(activity);

        assertEquals("build", saved.getName());
        assertEquals("Construire", saved.getDescription());
        assertEquals(List.of(new ActivityLine("dev", "standard"), new ActivityLine("ops", "admin")),
                saved.getLines());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void savingAnExistingActivityReplacesItsLines() {
        JpaActivityRepository repository = mock(JpaActivityRepository.class);
        JpaActivityProvider provider = new JpaActivityProvider(repository);
        ActivityEntity existing = activityEntity();
        when(repository.findById(3L)).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(any(ActivityEntity.class))).thenAnswer(i -> i.getArgument(0));
        Activity activity = new Activity();
        activity.setId(3L);
        activity.setName("build");
        activity.setCreatedAt(OffsetDateTime.parse("2030-01-01T00:00:00Z"));
        activity.setLines(List.of(new ActivityLine("dev", "standard")));

        Activity saved = provider.save(activity);

        assertEquals(List.of(new ActivityLine("dev", "standard")), saved.getLines());
        assertEquals(OffsetDateTime.parse("2026-01-01T00:00:00Z"), saved.getCreatedAt());
    }

    @Test
    void activitiesAreFoundCountedAndDeleted() {
        JpaActivityRepository repository = mock(JpaActivityRepository.class);
        JpaActivityProvider provider = new JpaActivityProvider(repository);
        ActivityEntity entity = activityEntity();
        when(repository.findByName("build")).thenReturn(Optional.of(entity));
        when(repository.findByName("absent")).thenReturn(Optional.empty());
        when(repository.existsByName("build")).thenReturn(true);
        when(repository.existsByLineRole("ops")).thenReturn(true);
        when(repository.findAll(Sort.by("name"))).thenReturn(List.of(entity));

        assertEquals(3L, provider.findByName("build").orElseThrow().getId());
        assertTrue(provider.findByName("absent").isEmpty());
        assertTrue(provider.existsByName("build"));
        assertTrue(provider.existsByRole("ops"));
        assertEquals(1, provider.findAll().size());
        provider.deleteByName("build");
        provider.deleteByName("absent");
        verify(repository).delete(entity);
    }

    // --- Assignations ---

    private AssignmentEntity assignmentEntity() {
        AssignmentEntity entity = new AssignmentEntity();
        entity.setId(11L);
        entity.setIdentityId(7L);
        entity.setContractId(5L);
        entity.setSource(AssignmentSource.ACTIVITY);
        entity.setActivityName("build");
        entity.setStartDate(LocalDate.of(2026, 1, 1));
        entity.setCreatedAt(OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        return entity;
    }

    @Test
    void anAssignmentIsSavedForTheIdentity() {
        JpaAssignmentRepository repository = mock(JpaAssignmentRepository.class);
        JpaAssignmentProvider provider = new JpaAssignmentProvider(repository, identities);
        when(repository.saveAndFlush(any(AssignmentEntity.class))).thenAnswer(i -> {
            AssignmentEntity e = i.getArgument(0);
            e.setId(12L);
            return e;
        });
        Assignment assignment = new Assignment();
        assignment.setEmployeeId("I000001");
        assignment.setContractId(5L);
        assignment.setSource(AssignmentSource.DIRECT);
        assignment.setRole("ops");
        assignment.setAccountType("admin");
        assignment.setReason("dépannage");
        assignment.setEndDate(LocalDate.of(2026, 12, 31));

        Assignment saved = provider.save(assignment);

        assertEquals(12L, saved.getId());
        assertEquals("I000001", saved.getEmployeeId());
        assertEquals("ops", saved.getRole());
        assertEquals("admin", saved.getAccountType());
        assertEquals("dépannage", saved.getReason());
        assertEquals(LocalDate.of(2026, 12, 31), saved.getEndDate());
        assertNull(saved.getActivity());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void savingAnExistingAssignmentKeepsItsCreationDate() {
        JpaAssignmentRepository repository = mock(JpaAssignmentRepository.class);
        JpaAssignmentProvider provider = new JpaAssignmentProvider(repository, identities);
        when(repository.findById(11L)).thenReturn(Optional.of(assignmentEntity()));
        when(repository.saveAndFlush(any(AssignmentEntity.class))).thenAnswer(i -> i.getArgument(0));
        Assignment assignment = new Assignment();
        assignment.setId(11L);
        assignment.setEmployeeId("I000001");
        assignment.setContractId(5L);
        assignment.setSource(AssignmentSource.ACTIVITY);
        assignment.setActivity("build");
        assignment.setCreatedAt(OffsetDateTime.parse("2030-01-01T00:00:00Z"));

        assertEquals(OffsetDateTime.parse("2026-01-01T00:00:00Z"), provider.save(assignment).getCreatedAt());
    }

    @Test
    void anAssignmentForAnUnknownIdentityIsRefused() {
        JpaAssignmentRepository repository = mock(JpaAssignmentRepository.class);
        JpaAssignmentProvider provider = new JpaAssignmentProvider(repository, identities);
        when(identities.findByEmployeeId("I999999")).thenReturn(Optional.empty());
        Assignment assignment = new Assignment();
        assignment.setEmployeeId("I999999");

        assertThrows(NotFoundException.class, () -> provider.save(assignment));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void assignmentsAreQueried() {
        JpaAssignmentRepository repository = mock(JpaAssignmentRepository.class);
        JpaAssignmentProvider provider = new JpaAssignmentProvider(repository, identities);
        AssignmentEntity entity = assignmentEntity();
        when(repository.findById(11L)).thenReturn(Optional.of(entity));
        when(repository.findByIdentityIdOrderById(7L)).thenReturn(List.of(entity));
        when(repository.findByActivityNameOrderById("build")).thenReturn(List.of(entity));
        when(repository.existsByActivityName("build")).thenReturn(true);
        when(repository.existsByRoleName("ops")).thenReturn(true);
        when(identities.findByEmployeeId("I000002")).thenReturn(Optional.empty());

        assertEquals("I000001", provider.findById(11L).orElseThrow().getEmployeeId());
        assertEquals(1, provider.findByEmployee("I000001").size());
        assertTrue(provider.findByEmployee("I000002").isEmpty());
        assertEquals(1, provider.findByActivity("build").size());
        assertTrue(provider.existsByActivity("build"));
        assertTrue(provider.existsByRole("ops"));
        provider.deleteById(11L);
        verify(repository).deleteById(11L);
    }

    @Test
    void anAssignmentOfAnOrphanIdentityHasNoEmployee() {
        JpaAssignmentRepository repository = mock(JpaAssignmentRepository.class);
        JpaAssignmentProvider provider = new JpaAssignmentProvider(repository, identities);
        AssignmentEntity entity = assignmentEntity();
        entity.setIdentityId(8L);
        when(identities.findById(8L)).thenReturn(Optional.empty());
        when(repository.findById(11L)).thenReturn(Optional.of(entity));

        assertNull(provider.findById(11L).orElseThrow().getEmployeeId());
    }

    // --- Droits effectifs ---

    private EffectiveRightEntity rightEntity() {
        EffectiveRightEntity entity = new EffectiveRightEntity();
        entity.setId(21L);
        entity.setIdentityId(7L);
        entity.setRoleName("ops");
        entity.setAccountType("admin");
        entity.setAccountIdentifier("I000001-adm");
        entity.setStartDate(LocalDate.of(2026, 1, 1));
        entity.setCreatedAt(OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        return entity;
    }

    @Test
    void aRightIsSavedWithItsOrderIds() {
        JpaEffectiveRightRepository repository = mock(JpaEffectiveRightRepository.class);
        JpaEffectiveRightProvider provider = new JpaEffectiveRightProvider(repository, identities);
        when(repository.saveAndFlush(any(EffectiveRightEntity.class))).thenAnswer(i -> {
            EffectiveRightEntity e = i.getArgument(0);
            e.setId(22L);
            return e;
        });
        UUID add = UUID.randomUUID();
        UUID remove = UUID.randomUUID();
        EffectiveRight right = new EffectiveRight();
        right.setEmployeeId("I000001");
        right.setRole("ops");
        right.setAccountType("admin");
        right.setAccount("I000001-adm");
        right.setStartDate(LocalDate.of(2026, 1, 1));
        right.setEndDate(LocalDate.of(2026, 12, 31));
        right.setAddOrderIds(List.of(add));
        right.setRemoveOrderIds(List.of(remove));

        EffectiveRight saved = provider.save(right);

        assertEquals(22L, saved.getId());
        assertEquals("I000001", saved.getEmployeeId());
        assertEquals("I000001-adm", saved.getAccount());
        assertEquals(List.of(add), saved.getAddOrderIds());
        assertEquals(List.of(remove), saved.getRemoveOrderIds());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void savingAnExistingRightKeepsItsCreationDate() {
        JpaEffectiveRightRepository repository = mock(JpaEffectiveRightRepository.class);
        JpaEffectiveRightProvider provider = new JpaEffectiveRightProvider(repository, identities);
        when(repository.findById(21L)).thenReturn(Optional.of(rightEntity()));
        when(repository.saveAndFlush(any(EffectiveRightEntity.class))).thenAnswer(i -> i.getArgument(0));
        EffectiveRight right = new EffectiveRight();
        right.setId(21L);
        right.setEmployeeId("I000001");
        right.setCreatedAt(OffsetDateTime.parse("2030-01-01T00:00:00Z"));

        assertEquals(OffsetDateTime.parse("2026-01-01T00:00:00Z"), provider.save(right).getCreatedAt());
    }

    @Test
    void aRightForAnUnknownIdentityIsRefused() {
        JpaEffectiveRightRepository repository = mock(JpaEffectiveRightRepository.class);
        JpaEffectiveRightProvider provider = new JpaEffectiveRightProvider(repository, identities);
        when(identities.findByEmployeeId("I999999")).thenReturn(Optional.empty());
        EffectiveRight right = new EffectiveRight();
        right.setEmployeeId("I999999");

        assertThrows(NotFoundException.class, () -> provider.save(right));
    }

    @Test
    void rightsAreListedPerIdentityAndDeleted() {
        JpaEffectiveRightRepository repository = mock(JpaEffectiveRightRepository.class);
        JpaEffectiveRightProvider provider = new JpaEffectiveRightProvider(repository, identities);
        EffectiveRightEntity entity = rightEntity();
        entity.setAddOrderIds(null);
        entity.setRemoveOrderIds(null);
        when(repository.findByIdentityIdOrderByRoleNameAscAccountTypeAscStartDateAsc(7L))
                .thenReturn(List.of(entity));
        when(identities.findByEmployeeId("I000002")).thenReturn(Optional.empty());

        List<EffectiveRight> rights = provider.findByEmployee("I000001");

        assertEquals(1, rights.size());
        assertTrue(rights.get(0).getAddOrderIds().isEmpty());
        assertTrue(rights.get(0).getRemoveOrderIds().isEmpty());
        assertTrue(provider.findByEmployee("I000002").isEmpty());
        provider.deleteById(21L);
        verify(repository).deleteById(21L);
    }
}
