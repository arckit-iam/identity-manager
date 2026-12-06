// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.model.RequestDecision;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.ValidationLevel;

class JpaRightRequestProviderTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-06T10:00:00Z");

    private JpaRightRequestRepository repository;
    private JpaRightRequestProvider provider;

    @BeforeEach
    void setUp() {
        repository = mock(JpaRightRequestRepository.class);
        provider = new JpaRightRequestProvider(repository);
        when(repository.saveAndFlush(any(RightRequestEntity.class))).thenAnswer(i -> {
            RightRequestEntity entity = i.getArgument(0);
            if (entity.getId() == null) {
                entity.setId(7L);
            }
            return entity;
        });
    }

    private static RightRequest request() {
        RightRequest request = new RightRequest();
        request.setEmployeeId("I000001");
        request.setContractId(3L);
        request.setRole("sm-ra-8592");
        request.setAccountType("standard");
        request.setReason("need");
        request.setStartDate(LocalDate.of(2026, 12, 7));
        request.setEndDate(LocalDate.of(2027, 1, 7));
        request.setRequestedBy("alice");
        request.setLevels(new ArrayList<>(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.ADMIN)));
        request.setDriftSystem("ldap://LDAP01");
        request.setDriftEntitlement("arc-readers");
        request.setDriftMember("uid=I000001");
        request.setCreatedAt(NOW);
        request.getDecisions().add(new RequestDecision(ValidationLevel.TEAM_MANAGER, "bob", true, "ok", NOW));
        return request;
    }

    @Test
    void savesAndRestoresARequestWithItsLevelsAndDecisions() {
        RightRequest saved = provider.save(request());

        assertEquals(7L, saved.getId());
        assertEquals("I000001", saved.getEmployeeId());
        assertEquals(3L, saved.getContractId());
        assertEquals("sm-ra-8592", saved.getRole());
        assertEquals(RequestStatus.PENDING, saved.getStatus());
        assertEquals(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.ADMIN), saved.getLevels());
        assertEquals("ldap://LDAP01", saved.getDriftSystem());
        assertEquals(1, saved.getDecisions().size());
        RequestDecision decision = saved.getDecisions().get(0);
        assertEquals(ValidationLevel.TEAM_MANAGER, decision.level());
        assertEquals("bob", decision.decidedBy());
        assertTrue(decision.approved());
        assertEquals("ok", decision.comment());
    }

    @Test
    void aRequestWithoutLevelIsStoredWithoutLevelColumn() {
        RightRequest noLevel = request();
        noLevel.setLevels(new ArrayList<>());

        RightRequest saved = provider.save(noLevel);

        assertEquals(List.of(), saved.getLevels());
    }

    @Test
    void updatesTheExistingEntityOfAKnownRequest() {
        RightRequestEntity existing = new RightRequestEntity();
        existing.setId(5L);
        when(repository.findById(5L)).thenReturn(Optional.of(existing));
        RightRequest update = request();
        update.setId(5L);
        update.setStatus(RequestStatus.APPROVED);
        update.setAssignmentId(11L);

        RightRequest saved = provider.save(update);

        assertEquals(5L, saved.getId());
        assertEquals(RequestStatus.APPROVED, saved.getStatus());
        assertEquals(11L, saved.getAssignmentId());
    }

    @Test
    void findsARequestById() {
        RightRequestEntity entity = new RightRequestEntity();
        entity.setId(5L);
        entity.setStatus("PENDING");
        when(repository.findById(5L)).thenReturn(Optional.of(entity));
        when(repository.findById(6L)).thenReturn(Optional.empty());

        assertEquals(5L, provider.findById(5L).orElseThrow().getId());
        assertTrue(provider.findById(6L).isEmpty());
    }

    @Test
    void listsAllRequestsOrByStatus() {
        RightRequestEntity entity = new RightRequestEntity();
        entity.setId(5L);
        entity.setStatus("PENDING");
        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(entity));
        when(repository.findByStatusOrderByCreatedAtDesc("PENDING")).thenReturn(List.of(entity));
        when(repository.findByStatusOrderByCreatedAtDesc("REJECTED")).thenReturn(List.of());

        assertEquals(1, provider.findAll(null).size());
        assertEquals(1, provider.findAll(RequestStatus.PENDING).size());
        assertEquals(0, provider.findAll(RequestStatus.REJECTED).size());
    }

    @Test
    void findsThePendingRequestOfADrift() {
        RightRequestEntity entity = new RightRequestEntity();
        entity.setId(5L);
        entity.setStatus("PENDING");
        when(repository
                .findFirstByStatusAndDriftSystemIgnoreCaseAndDriftEntitlementIgnoreCaseAndDriftMemberIgnoreCase(
                        "PENDING", "ldap://LDAP01", "arc-readers", "uid=I000001"))
                .thenReturn(Optional.of(entity));

        assertEquals(5L, provider.findPendingByDrift("ldap://LDAP01", "arc-readers", "uid=I000001").orElseThrow().getId());
        assertNull(provider.findPendingByDrift("ldap://LDAP01", "arc-readers", "uid=other").orElse(null));
    }
}
