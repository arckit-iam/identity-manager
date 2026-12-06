// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.exception.InvalidAccountException;

class ValidationLevelTest {

    @Test
    void parsesALevelIgnoringCaseAndSpaces() {
        assertEquals(ValidationLevel.TEAM_MANAGER, ValidationLevel.parse(" team_manager "));
        assertEquals(ValidationLevel.ADMIN, ValidationLevel.parse("ADMIN"));
    }

    @Test
    void refusesAMissingLevel() {
        assertThrows(InvalidAccountException.class, () -> ValidationLevel.parse(null));
        assertThrows(InvalidAccountException.class, () -> ValidationLevel.parse("  "));
    }

    @Test
    void refusesAnUnknownLevel() {
        InvalidAccountException error = assertThrows(InvalidAccountException.class, () -> ValidationLevel.parse("boss"));

        assertEquals("Unknown validation level: boss (TEAM_MANAGER, PUBLISHER or ADMIN)", error.getMessage());
    }

    @Test
    void mergesLevelsWithoutDuplicateInIncreasingResponsibility() {
        List<ValidationLevel> merged = ValidationLevel.union(List.of(
                List.of(ValidationLevel.ADMIN, ValidationLevel.PUBLISHER),
                List.of(ValidationLevel.PUBLISHER, ValidationLevel.TEAM_MANAGER),
                List.of()));

        assertEquals(List.of(ValidationLevel.TEAM_MANAGER, ValidationLevel.PUBLISHER, ValidationLevel.ADMIN), merged);
        assertEquals(List.of(), ValidationLevel.union(List.of()));
    }
}
