// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.consume;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;

import arckit.identitymanager.domain.service.AccountManager;

class AccountDiscoveryListenerTest {

    private final AccountManager manager = mock(AccountManager.class);
    private final AccountDiscoveryListener listener = new AccountDiscoveryListener(manager, new ObjectMapper());

    @Test
    void forwardsTheDisplayNameAndTheEventType() {
        listener.onIdentityEvent("""
                {"eventType":"CREATED","name":"CN=svc","displayName":"svc-compta-batch","type":"user","other":1}""");

        verify(manager).discover("svc-compta-batch", "CREATED");
    }

    @Test
    void prefersTheTechnicalNameOverAHumanReadableDisplayName() {
        listener.onIdentityEvent("{\"eventType\":\"CREATED\",\"name\":\"carol\",\"displayName\":\"Carol Petit\"}");

        verify(manager).discover("carol", "CREATED");
    }

    @Test
    void fallsBackOnTheNameWhenThereIsNoDisplayName() {
        listener.onIdentityEvent("{\"eventType\":\"DELETED\",\"name\":\"svc-x-batch\",\"displayName\":\" \"}");

        verify(manager).discover("svc-x-batch", "DELETED");
    }

    @Test
    void processesTheEventInTheCompanyItNames() {
        java.util.concurrent.atomic.AtomicReference<String> seen = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(i -> {
            seen.set(arckit.identitymanager.adapters.tenancy.CompanyContext.current());
            return null;
        }).when(manager).discover("svc-a-batch", "CREATED");

        listener.onIdentityEvent("{\"eventType\":\"CREATED\",\"name\":\"svc-a-batch\",\"company\":\"acme\"}");
        org.junit.jupiter.api.Assertions.assertEquals("acme", seen.get());

        listener.onIdentityEvent("{\"eventType\":\"CREATED\",\"name\":\"svc-a-batch\"}");
        org.junit.jupiter.api.Assertions.assertEquals("default", seen.get());
    }

    @Test
    void dropsAnEventWithAMalformedCompany() {
        listener.onIdentityEvent("{\"eventType\":\"CREATED\",\"name\":\"svc-a-batch\",\"company\":\"../x\"}");

        verify(manager, never()).discover(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void ignoresUnreadableMessages() {
        listener.onIdentityEvent("not json");

        verify(manager, never()).discover(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }
}
