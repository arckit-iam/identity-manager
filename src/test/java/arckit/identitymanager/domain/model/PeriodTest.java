// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

class PeriodTest {

    private static LocalDate d(int month, int day) {
        return LocalDate.of(2026, month, day);
    }

    @Test
    void rejectsAnEndBeforeTheStart() {
        assertThrows(IllegalArgumentException.class, () -> new Period(d(2, 1), d(1, 1)));
    }

    @Test
    void intersectsBoundedAndOpenPeriods() {
        Period contract = new Period(d(1, 1), d(12, 31));
        assertEquals(new Period(d(3, 1), d(6, 30)),
                contract.intersect(new Period(d(3, 1), d(6, 30))).orElseThrow());
        assertEquals(contract, contract.intersect(new Period(null, null)).orElseThrow());
        assertEquals(new Period(d(1, 1), d(5, 1)), contract.intersect(new Period(null, d(5, 1))).orElseThrow());
        assertEquals(new Period(d(5, 1), d(12, 31)), contract.intersect(new Period(d(5, 1), null)).orElseThrow());
        assertEquals(new Period(d(5, 1), d(5, 1)),
                new Period(d(5, 1), null).intersect(new Period(null, d(5, 1))).orElseThrow());
    }

    @Test
    void disjointPeriodsDoNotIntersect() {
        assertTrue(new Period(d(1, 1), d(1, 31)).intersect(new Period(d(2, 1), null)).isEmpty());
        assertFalse(new Period(d(1, 1), d(1, 31)).overlaps(new Period(d(3, 1), d(3, 5))));
        assertTrue(new Period(d(1, 1), d(1, 31)).overlaps(new Period(d(1, 31), d(3, 5))));
    }

    @Test
    void knowsWhenItIsOver() {
        assertTrue(new Period(d(1, 1), d(1, 31)).endedBefore(d(2, 1)));
        assertFalse(new Period(d(1, 1), d(1, 31)).endedBefore(d(1, 31)));
        assertFalse(new Period(d(1, 1), null).endedBefore(d(12, 31)));
    }

    @Test
    void mergesOverlappingAndContiguousPeriodsButNotSeparatedOnes() {
        assertEquals(List.of(new Period(d(1, 1), d(3, 31))),
                Period.merge(List.of(new Period(d(2, 1), d(3, 31)), new Period(d(1, 1), d(2, 15)))));
        assertEquals(List.of(new Period(d(1, 1), d(2, 28))),
                Period.merge(List.of(new Period(d(1, 1), d(1, 31)), new Period(d(2, 1), d(2, 28)))));
        assertEquals(List.of(new Period(d(1, 1), d(1, 30)), new Period(d(2, 1), d(2, 28))),
                Period.merge(List.of(new Period(d(2, 1), d(2, 28)), new Period(d(1, 1), d(1, 30)))));
    }

    @Test
    void anOpenEndedPeriodAbsorbsTheOthers() {
        assertEquals(List.of(new Period(d(1, 1), null)),
                Period.merge(List.of(new Period(d(1, 1), null), new Period(d(3, 1), d(4, 1)))));
        assertEquals(List.of(new Period(d(1, 1), null)),
                Period.merge(List.of(new Period(d(1, 1), d(5, 1)), new Period(d(3, 1), null))));
        assertEquals(List.of(new Period(d(1, 1), d(6, 1))),
                Period.merge(List.of(new Period(d(1, 1), d(6, 1)), new Period(d(3, 1), d(4, 1)))));
        assertTrue(Period.merge(List.of()).isEmpty());
    }
}
