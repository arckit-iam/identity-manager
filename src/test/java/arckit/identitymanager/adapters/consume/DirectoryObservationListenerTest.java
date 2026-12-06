// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.consume;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import tools.jackson.databind.ObjectMapper;

import arckit.identitymanager.domain.model.EntitlementObservation;
import arckit.identitymanager.domain.model.MembershipObservation;
import arckit.identitymanager.domain.service.DirectoryObserver;

class DirectoryObservationListenerTest {

    private final DirectoryObserver observer = mock(DirectoryObserver.class);
    private final DirectoryObservationListener listener =
            new DirectoryObservationListener(observer, new ObjectMapper());

    @Test
    void forwardsAnEntitlementEvent() {
        listener.onEntitlementEvent("""
                {"id":"e1","timestamp":"2026-12-06T10:00:00Z","eventType":"CREATED","source":"openldap",
                 "system":"ldap://LDAP01","name":"compta","displayName":"compta","externalId":"u-1",
                 "type":"group","origin":"external","changedAttributes":[]}""");

        ArgumentCaptor<EntitlementObservation> captor = ArgumentCaptor.forClass(EntitlementObservation.class);
        verify(observer).observe(captor.capture());
        EntitlementObservation observed = captor.getValue();
        assertEquals("e1", observed.eventId());
        assertEquals("CREATED", observed.eventType());
        assertEquals("ldap://LDAP01", observed.system());
        assertEquals("compta", observed.name());
        assertEquals("external", observed.origin());
        assertEquals(OffsetDateTime.parse("2026-12-06T10:00:00Z"), observed.timestamp());
    }

    @Test
    void forwardsAnAssignmentEventWithItsMemberAndGroup() {
        listener.onAssignmentEvent("""
                {"id":"a1","timestamp":"2026-12-06T10:00:00Z","eventType":"ADDED","system":"ldap://LDAP01",
                 "identity":{"name":"uid=alice,ou=people,dc=x","displayName":"alice","type":"user"},
                 "entitlement":{"name":"compta","displayName":"compta","type":"group"},
                 "origin":"external"}""");

        ArgumentCaptor<MembershipObservation> captor = ArgumentCaptor.forClass(MembershipObservation.class);
        verify(observer).observe(captor.capture());
        MembershipObservation observed = captor.getValue();
        assertEquals("ADDED", observed.eventType());
        assertEquals("uid=alice,ou=people,dc=x", observed.member());
        assertEquals("alice", observed.memberDisplayName());
        assertEquals("compta", observed.entitlement());
        assertEquals("external", observed.origin());
    }

    @Test
    void keepsAnEventWhoseTimestampIsUnreadable() {
        listener.onEntitlementEvent("{\"name\":\"compta\",\"timestamp\":\"2026-12-06 10:00:00 +0100\"}");

        ArgumentCaptor<EntitlementObservation> captor = ArgumentCaptor.forClass(EntitlementObservation.class);
        verify(observer).observe(captor.capture());
        assertEquals(null, captor.getValue().timestamp());
    }

    @Test
    void processesTheEventInTheCompanyItNames() {
        java.util.concurrent.atomic.AtomicReference<String> seen = new java.util.concurrent.atomic.AtomicReference<>();
        org.mockito.Mockito.doAnswer(i -> {
            seen.set(arckit.identitymanager.adapters.tenancy.CompanyContext.current());
            return null;
        }).when(observer).observe(any(EntitlementObservation.class));

        listener.onEntitlementEvent("{\"name\":\"compta\",\"company\":\"acme\"}");
        assertEquals("acme", seen.get());

        listener.onEntitlementEvent("{\"name\":\"compta\"}");
        assertEquals("default", seen.get());
    }

    @Test
    void dropsAnEventWithAMalformedCompany() {
        listener.onEntitlementEvent("{\"name\":\"compta\",\"company\":\"../x\"}");
        listener.onAssignmentEvent(
                "{\"identity\":{\"name\":\"a\"},\"entitlement\":{\"name\":\"g\"},\"company\":\"../x\"}");

        verify(observer, never()).observe(any(EntitlementObservation.class));
        verify(observer, never()).observe(any(MembershipObservation.class));
    }

    @Test
    void ignoresAnAssignmentWithoutMemberOrGroup() {
        listener.onAssignmentEvent("{\"eventType\":\"ADDED\",\"identity\":{\"name\":\"alice\"}}");

        verify(observer, never()).observe(any(MembershipObservation.class));
    }

    @Test
    void ignoresUnreadableMessages() {
        listener.onEntitlementEvent("not json");
        listener.onAssignmentEvent("not json");

        verify(observer, never()).observe(any(EntitlementObservation.class));
        verify(observer, never()).observe(any(MembershipObservation.class));
    }
}
