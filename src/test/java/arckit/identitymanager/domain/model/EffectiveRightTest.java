// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

class EffectiveRightTest {

    @Test
    void exposesItsPeriod() {
        EffectiveRight right = new EffectiveRight();
        right.setStartDate(LocalDate.of(2026, 1, 1));
        right.setEndDate(LocalDate.of(2026, 6, 30));

        assertEquals(new Period(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30)), right.period());
    }
}
