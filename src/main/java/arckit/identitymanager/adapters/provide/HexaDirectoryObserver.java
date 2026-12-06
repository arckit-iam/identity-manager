// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import arckit.identitymanager.domain.model.EntitlementObservation;
import arckit.identitymanager.domain.model.MembershipObservation;
import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.model.ObservedMembership;
import arckit.identitymanager.domain.port.DirectoryObservationProvider;
import arckit.identitymanager.domain.service.DirectoryObserver;

@Service
public class HexaDirectoryObserver implements DirectoryObserver {

    private static final String CREATED = "CREATED";
    private static final String DELETED = "DELETED";
    private static final String ADDED = "ADDED";
    private static final String REMOVED = "REMOVED";

    private final DirectoryObservationProvider observations;

    @Autowired
    HexaDirectoryObserver(DirectoryObservationProvider observations) {
        this.observations = observations;
    }

    @Override
    @Transactional
    public void observe(EntitlementObservation observation) {
        if (isBlank(observation.name())) {
            return;
        }
        String system = nullToEmpty(observation.system());
        OffsetDateTime at = observation.timestamp() != null ? observation.timestamp() : OffsetDateTime.now();
        Optional<ObservedEntitlement> known = observations.findEntitlement(system, observation.name());
        if (known.isPresent() && isStale(known.get().getLastEventAt(), known.get().getLastEventId(), at,
                observation.eventId())) {
            return;
        }
        ObservedEntitlement entitlement = known.orElseGet(ObservedEntitlement::new);
        boolean created = known.isEmpty();
        if (created) {
            entitlement.setSystem(system);
            entitlement.setName(observation.name());
            entitlement.setFirstSeenAt(at);
        }
        String eventType = observation.eventType();
        // L'origine d'un groupe est celle de l'evenement qui l'a cree ou supprime : une modification faite
        // plus tard hors d'ARC ne fait pas passer pour externe un groupe qu'ARC a cree.
        if (created || CREATED.equalsIgnoreCase(eventType) || DELETED.equalsIgnoreCase(eventType)) {
            entitlement.setOrigin(observation.origin());
        }
        entitlement.setDeleted(DELETED.equalsIgnoreCase(eventType));
        if (!isBlank(observation.displayName())) {
            entitlement.setDisplayName(observation.displayName());
        }
        if (!isBlank(observation.externalId())) {
            entitlement.setExternalId(observation.externalId());
        }
        if (!isBlank(observation.type())) {
            entitlement.setType(observation.type());
        }
        entitlement.setLastEventId(observation.eventId());
        entitlement.setLastEventType(eventType);
        entitlement.setLastEventAt(at);
        observations.save(entitlement);
    }

    @Override
    @Transactional
    public void observe(MembershipObservation observation) {
        String eventType = observation.eventType();
        boolean added = ADDED.equalsIgnoreCase(eventType);
        if (isBlank(observation.member()) || isBlank(observation.entitlement())
                || !(added || REMOVED.equalsIgnoreCase(eventType))) {
            return;
        }
        String system = nullToEmpty(observation.system());
        OffsetDateTime at = observation.timestamp() != null ? observation.timestamp() : OffsetDateTime.now();
        Optional<ObservedMembership> known = observations.findMembership(system, observation.member(),
                observation.entitlement());
        if (known.isPresent() && isStale(known.get().getLastEventAt(), known.get().getLastEventId(), at,
                observation.eventId())) {
            return;
        }
        ObservedMembership membership = known.orElseGet(ObservedMembership::new);
        if (known.isEmpty()) {
            membership.setSystem(system);
            membership.setMember(observation.member());
            membership.setEntitlement(observation.entitlement());
        }
        if (!isBlank(observation.memberDisplayName())) {
            membership.setMemberDisplayName(observation.memberDisplayName());
        }
        membership.setPresent(added);
        membership.setOrigin(observation.origin());
        membership.setLastEventId(observation.eventId());
        membership.setLastEventType(eventType);
        membership.setLastEventAt(at);
        observations.save(membership);
    }

    /** Un evenement deja vu, ou plus ancien que le dernier connu, ne doit pas ecraser l'etat. */
    private static boolean isStale(OffsetDateTime knownAt, String knownId, OffsetDateTime at, String eventId) {
        if (knownId != null && Objects.equals(knownId, eventId)) {
            return true;
        }
        return knownAt != null && at.isBefore(knownAt);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
