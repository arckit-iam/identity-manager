// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;

class AccountLifecycleTest {

    @Test
    void defaultsMeanNoLeadAndNoGrace() {
        AccountLifecycle lifecycle = AccountLifecycle.DEFAULT;

        assertEquals(0, lifecycle.create());
        assertEquals(0, lifecycle.enable());
        assertEquals(0, lifecycle.disable());
        assertEquals(0, lifecycle.delete());
    }

    @Test
    void enableDefaultsToCreateAndDisableDefaultsToDelete() {
        AccountLifecycle lifecycle = new AccountLifecycle(10, null, null, 30);

        assertEquals(10, lifecycle.enable());
        assertEquals(30, lifecycle.disable());
        assertEquals(30, lifecycle.delete());
    }

    @Test
    void explicitValuesWin() {
        AccountLifecycle lifecycle = new AccountLifecycle(10, 3, 5, 30);

        assertEquals(3, lifecycle.enable());
        assertEquals(5, lifecycle.disable());
    }

    @Test
    void rejectsIncoherentOrOutOfRangeValues() {
        assertThrows(InvalidAccountException.class, () -> new AccountLifecycle(2, 5, null, null));
        assertThrows(InvalidAccountException.class, () -> new AccountLifecycle(null, null, 5, 2));
        assertThrows(InvalidAccountException.class, () -> new AccountLifecycle(-1, null, null, null));
        assertThrows(InvalidAccountException.class, () -> new AccountLifecycle(null, null, null, 3651));
        assertThrows(InvalidAccountException.class, () -> new AccountLifecycle(null, 1, null, null));
    }

    @Test
    void aScheduleDropsStepsThatAreNotSteps() {
        LocalDate today = LocalDate.of(2026, 6, 15);
        LocalDate start = today.plusDays(5);

        AccountSchedule plan = new AccountSchedule(start, start, today.plusDays(40), today.plusDays(40))
                .normalized(today);
        assertNull(plan.enableDate());
        assertNull(plan.disableDate());

        AccountSchedule kept = new AccountSchedule(start, start.plusDays(2), today.plusDays(30), today.plusDays(40))
                .normalized(today);
        assertEquals(start.plusDays(2), kept.enableDate());
        assertEquals(today.plusDays(30), kept.disableDate());

        // Une activation passée sur un compte déjà créé n'est plus une étape.
        assertNull(new AccountSchedule(null, today.minusDays(3), null, null).normalized(today).enableDate());
    }
}
