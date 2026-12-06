// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.publish;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.AccountOrder.Action;

class OrderRequestDtoAccountStateTest {

    private static AccountOrder order(Action action, boolean enabled) {
        return new AccountOrder(UUID.randomUUID(), action, "I000001", "standard", "I000001", Map.of(),
                OffsetDateTime.now(), "c", "ad://AD01", enabled);
    }

    @Test
    void enableAndDisableAreModificationsOfTheAccountState() {
        OrderRequestDto enable = OrderRequestDto.from(order(Action.ENABLE, true), "ldap://LDAP01", "im");
        OrderRequestDto disable = OrderRequestDto.from(order(Action.DISABLE, true), "ldap://LDAP01", "im");

        assertEquals("MODIFY", enable.getAction());
        assertEquals("true", enable.getAttributes().get("accountEnabled"));
        assertEquals("MODIFY", disable.getAction());
        assertEquals("false", disable.getAttributes().get("accountEnabled"));
        assertEquals("ad://AD01", disable.getTargetSystem());
        assertFalse(disable.getAttributes().containsKey("employeeId"));
    }

    @Test
    void aDisabledCreationCarriesTheStateAndAnEnabledOneDoesNot() {
        OrderRequestDto disabled = OrderRequestDto.from(order(Action.CREATE, false), "ldap://LDAP01", "im");
        OrderRequestDto enabled = OrderRequestDto.from(order(Action.CREATE, true), "ldap://LDAP01", "im");

        assertEquals("CREATE", disabled.getAction());
        assertEquals("false", disabled.getAttributes().get("accountEnabled"));
        assertFalse(enabled.getAttributes().containsKey("accountEnabled"));
    }

    @Test
    void aCreationCarriesTheRoutingOfTheCredentialsAndOtherActionsDoNot() {
        Map<String, String> routing = Map.of(AccountOrder.TENANT, "acme", AccountOrder.NOTIFY_TEMPORARY_EMAIL,
                "marie@example.org", AccountOrder.NOTIFY_EMAIL, " ");
        AccountOrder create = new AccountOrder(UUID.randomUUID(), Action.CREATE, "I000001", "standard", "I000001",
                Map.of(), OffsetDateTime.now(), "c", "ad://AD01", true, routing);
        AccountOrder disable = new AccountOrder(UUID.randomUUID(), Action.DISABLE, "I000001", "standard", "I000001",
                Map.of(), OffsetDateTime.now(), "c", "ad://AD01", true, routing);

        Map<String, String> attributes = OrderRequestDto.from(create, "ldap://LDAP01", "im").getAttributes();

        assertEquals("acme", attributes.get("arc.tenant"));
        assertEquals("marie@example.org", attributes.get("arc.notify.temporaryEmail"));
        assertFalse(attributes.containsKey("arc.notify.email"));
        assertFalse(OrderRequestDto.from(disable, "ldap://LDAP01", "im").getAttributes().containsKey("arc.tenant"));
    }
}
