// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.consume;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import arckit.identitymanager.adapters.tenancy.CompanyContext;
import arckit.identitymanager.domain.model.EntitlementObservation;
import arckit.identitymanager.domain.model.MembershipObservation;
import arckit.identitymanager.domain.service.DirectoryObserver;

/**
 * Retient l'état de l'annuaire décrit par les agents sur {@code arc.sync.entitlement} (groupes) et
 * {@code arc.sync.assignment} (appartenances), pour repérer les écarts avec ARC ({@code GET /drifts}). Activé avec la
 * découverte des comptes : {@code arc.discovery.enabled=true}.
 */
@Component
@ConditionalOnProperty(name = "arc.discovery.enabled", havingValue = "true")
public class DirectoryObservationListener {

    private static final Logger log = LoggerFactory.getLogger(DirectoryObservationListener.class);

    private final DirectoryObserver observer;
    private final ObjectMapper objectMapper;

    public DirectoryObservationListener(DirectoryObserver observer, ObjectMapper objectMapper) {
        this.observer = observer;
        this.objectMapper = objectMapper;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EntitlementEvent(String id, String timestamp, String eventType, String system, String name,
            String displayName, String externalId, String type, String origin, String company) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Reference(String name, String displayName) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AssignmentEvent(String id, String timestamp, String eventType, String system, Reference identity,
            Reference entitlement, String origin, String company) {
    }

    @KafkaListener(topics = "${arc.discovery.entitlement-topic:arc.sync.entitlement}")
    public void onEntitlementEvent(String payload) {
        try {
            EntitlementEvent event = objectMapper.readValue(payload, EntitlementEvent.class);
            CompanyContext.runAs(event.company(), () -> observer.observe(new EntitlementObservation(event.id(),
                    event.eventType(), event.system(), event.name(), event.displayName(), event.externalId(),
                    event.type(), event.origin(), parse(event.timestamp()))));
        } catch (JacksonException e) {
            // Un message illisible ne doit pas bloquer la consommation du topic.
            log.warn("Ignored unreadable entitlement event: {}", e.getOriginalMessage());
        } catch (IllegalArgumentException e) {
            // Entreprise mal formee : l'evenement est ecarte, il ne doit ni bloquer le topic ni toucher une autre entreprise.
            log.warn("Ignored entitlement event with an invalid company");
        }
    }

    @KafkaListener(topics = "${arc.discovery.assignment-topic:arc.sync.assignment}")
    public void onAssignmentEvent(String payload) {
        try {
            AssignmentEvent event = objectMapper.readValue(payload, AssignmentEvent.class);
            if (event.identity() == null || event.entitlement() == null) {
                log.warn("Ignored assignment event without identity or entitlement");
                return;
            }
            CompanyContext.runAs(event.company(), () -> observer.observe(new MembershipObservation(event.id(),
                    event.eventType(), event.system(), event.identity().name(), event.identity().displayName(),
                    event.entitlement().name(), event.origin(), parse(event.timestamp()))));
        } catch (JacksonException e) {
            log.warn("Ignored unreadable assignment event: {}", e.getOriginalMessage());
        } catch (IllegalArgumentException e) {
            log.warn("Ignored assignment event with an invalid company");
        }
    }

    /** Date de l'evenement ; absente ou illisible, {@code null} (l'observateur retient alors l'heure de reception). */
    private static OffsetDateTime parse(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(timestamp);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
