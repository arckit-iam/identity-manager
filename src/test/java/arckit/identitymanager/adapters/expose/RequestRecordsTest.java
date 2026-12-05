// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;

class RequestRecordsTest {

    @Test
    void datesRequestWithoutActivationDates() {
        DatesRequest request = new DatesRequest(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertEquals(LocalDate.of(2026, 1, 1), request.startDate());
        assertNull(request.enableDate());
        assertNull(request.disableDate());
        assertEquals(LocalDate.of(2026, 12, 31), request.endDate());
    }

    @Test
    void createAccountRequestWithoutActivationDates() {
        CreateAccountRequest request = new CreateAccountRequest("e1234", "standard", "I000001", Map.of(),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        assertEquals("e1234", request.identifier());
        assertNull(request.enableDate());
        assertNull(request.disableDate());
        assertEquals(LocalDate.of(2026, 12, 31), request.endDate());
    }
}
