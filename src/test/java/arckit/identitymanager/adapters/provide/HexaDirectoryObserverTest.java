// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import arckit.identitymanager.domain.model.EntitlementObservation;
import arckit.identitymanager.domain.model.MembershipObservation;
import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.model.ObservedMembership;
import arckit.identitymanager.domain.port.DirectoryObservationProvider;

class HexaDirectoryObserverTest {

    private static final OffsetDateTime T1 = OffsetDateTime.parse("2026-12-06T10:00:00Z");
    private static final OffsetDateTime T2 = T1.plusMinutes(5);

    private DirectoryObservationProvider provider;
    private HexaDirectoryObserver observer;

    @BeforeEach
    void setUp() {
        provider = mock(DirectoryObservationProvider.class);
        observer = new HexaDirectoryObserver(provider);
        when(provider.findEntitlement(any(), any())).thenReturn(Optional.empty());
        when(provider.findMembership(any(), any(), any())).thenReturn(Optional.empty());
    }

    private static EntitlementObservation entitlement(String id, String type, String origin, OffsetDateTime at) {
        return new EntitlementObservation(id, type, "ldap://L", "compta", "compta", "u-1", "group", origin, at);
    }

    private static MembershipObservation membership(String id, String type, String origin, OffsetDateTime at) {
        return new MembershipObservation(id, type, "ldap://L", "uid=alice", "alice", "compta", origin, at);
    }

    private ObservedEntitlement savedEntitlement() {
        ArgumentCaptor<ObservedEntitlement> captor = ArgumentCaptor.forClass(ObservedEntitlement.class);
        verify(provider).save(captor.capture());
        return captor.getValue();
    }

    private ObservedMembership savedMembership() {
        ArgumentCaptor<ObservedMembership> captor = ArgumentCaptor.forClass(ObservedMembership.class);
        verify(provider).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void recordsANewGroupWithItsOrigin() {
        observer.observe(entitlement("e1", "CREATED", "external", T1));

        ObservedEntitlement saved = savedEntitlement();
        assertEquals("compta", saved.getName());
        assertEquals("ldap://L", saved.getSystem());
        assertEquals("external", saved.getOrigin());
        assertFalse(saved.isDeleted());
        assertEquals(T1, saved.getFirstSeenAt());
    }

    @Test
    void recordsTheDeletionOfAGroup() {
        ObservedEntitlement known = new ObservedEntitlement();
        known.setName("compta");
        known.setOrigin("arc-agent");
        known.setLastEventId("e1");
        known.setLastEventAt(T1);
        when(provider.findEntitlement("ldap://L", "compta")).thenReturn(Optional.of(known));

        observer.observe(entitlement("e2", "DELETED", "external", T2));

        ObservedEntitlement saved = savedEntitlement();
        assertTrue(saved.isDeleted());
        assertEquals("external", saved.getOrigin());
    }

    @Test
    void aLaterExternalModificationDoesNotChangeWhoCreatedTheGroup() {
        ObservedEntitlement known = new ObservedEntitlement();
        known.setName("compta");
        known.setOrigin("arc-agent");
        known.setLastEventId("e1");
        known.setLastEventAt(T1);
        when(provider.findEntitlement("ldap://L", "compta")).thenReturn(Optional.of(known));

        observer.observe(entitlement("e2", "MODIFIED", "external", T2));

        ObservedEntitlement saved = savedEntitlement();
        assertEquals("arc-agent", saved.getOrigin());
        assertFalse(saved.isDeleted());
    }

    @Test
    void ignoresAnEventAlreadySeenOrOlderThanTheKnownState() {
        ObservedEntitlement known = new ObservedEntitlement();
        known.setName("compta");
        known.setLastEventId("e2");
        known.setLastEventAt(T2);
        when(provider.findEntitlement("ldap://L", "compta")).thenReturn(Optional.of(known));

        observer.observe(entitlement("e2", "DELETED", "external", T2));
        observer.observe(entitlement("e1", "DELETED", "external", T1));

        verify(provider, never()).save(any(ObservedEntitlement.class));
    }

    @Test
    void ignoresAnEntitlementWithoutName() {
        observer.observe(new EntitlementObservation("e1", "CREATED", "ldap://L", " ", null, null, null, null, T1));

        verify(provider, never()).save(any(ObservedEntitlement.class));
    }

    @Test
    void recordsAMemberAddedThenRemoved() {
        observer.observe(membership("a1", "ADDED", "external", T1));

        ObservedMembership added = savedMembership();
        assertTrue(added.isPresent());
        assertEquals("uid=alice", added.getMember());
        assertEquals("external", added.getOrigin());

        ObservedMembership known = new ObservedMembership();
        known.setPresent(true);
        known.setLastEventId("a1");
        known.setLastEventAt(T1);
        when(provider.findMembership("ldap://L", "uid=alice", "compta")).thenReturn(Optional.of(known));

        observer.observe(membership("a2", "REMOVED", null, T2));

        assertFalse(known.isPresent());
        assertNull(known.getOrigin());
    }

    @Test
    void ignoresAnAssignmentThatIsNeitherAddedNorRemoved() {
        observer.observe(membership("a1", "MODIFIED", "external", T1));

        verify(provider, never()).save(any(ObservedMembership.class));
    }

    @Test
    void usesTheReceptionTimeWhenTheEventHasNoTimestamp() {
        observer.observe(membership("a1", "ADDED", "external", null));

        assertTrue(savedMembership().getLastEventAt() != null);
    }
}
