// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.model.RequestDecision;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.ValidationLevel;

class RightRequestDtoTest {

    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-06T10:00:00Z");

    @Test
    void exposesLevelsCurrentLevelDecisionsAndDrift() {
        RightRequest request = new RightRequest();
        request.setId(4L);
        request.setEmployeeId("I000001");
        request.setRole("sm-ra-8592");
        request.setLevels(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.ADMIN));
        request.setLevelIndex(1);
        request.setDriftSystem("ldap://LDAP01");
        request.setDriftEntitlement("arc-readers");
        request.setDriftMember("uid=I000001");
        request.getDecisions().add(new RequestDecision(ValidationLevel.TEAM_MANAGER, "bob", true, "ok", NOW));

        RightRequestDto dto = RightRequestDto.of(request);

        assertEquals("PENDING", dto.status());
        assertEquals(List.of("TEAM_MANAGER", "ADMIN"), dto.levels());
        assertEquals("ADMIN", dto.currentLevel());
        assertEquals(new RightRequestDto.DecisionDto("TEAM_MANAGER", "bob", true, "ok", NOW), dto.decisions().get(0));
        assertEquals(new RightRequestDto.DriftRefDto("ldap://LDAP01", "arc-readers", "uid=I000001"), dto.drift());
    }

    @Test
    void aDecidedRequestWithoutDriftHasNoCurrentLevelNorDrift() {
        RightRequest request = new RightRequest();
        request.setStatus(RequestStatus.APPROVED);
        request.setLevels(List.of(ValidationLevel.ADMIN));
        request.setLevelIndex(1);

        RightRequestDto dto = RightRequestDto.of(request);

        assertNull(dto.currentLevel());
        assertNull(dto.drift());
    }
}
