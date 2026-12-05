// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.consume;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import arckit.identitymanager.adapters.tenancy.CompanyContext;
import arckit.identitymanager.domain.service.AccountManager;

/**
 * Découvre les comptes non utilisateurs dans les événements d'identité consolidés (arc.sync.identity).
 * Désactivé par défaut : {@code arc.discovery.enabled=true} pour l'activer.
 */
@Component
@ConditionalOnProperty(name = "arc.discovery.enabled", havingValue = "true")
public class AccountDiscoveryListener {

    private static final Logger log = LoggerFactory.getLogger(AccountDiscoveryListener.class);

    private final AccountManager accountManager;
    private final ObjectMapper objectMapper;

    public AccountDiscoveryListener(AccountManager accountManager, ObjectMapper objectMapper) {
        this.accountManager = accountManager;
        this.objectMapper = objectMapper;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record IdentityEvent(String eventType, String name, String displayName, String company) {
        String identifier() {
            // "name" est l'identifiant technique (uid LDAP, sAMAccountName) sauf s'il s'agit d'un DN ;
            // "displayName" est alors la meilleure valeur disponible.
            boolean usableName = name != null && !name.isBlank() && !name.contains("=");
            if (usableName) {
                return name;
            }
            return displayName != null && !displayName.isBlank() ? displayName : name;
        }
    }

    @KafkaListener(topics = "${arc.discovery.topic:arc.sync.identity}")
    public void onIdentityEvent(String payload) {
        try {
            IdentityEvent event = objectMapper.readValue(payload, IdentityEvent.class);
            // Hors requete, l'entreprise vient de l'evenement (champ company) ; absent, c'est 'default'.
            CompanyContext.runAs(event.company(), () -> accountManager.discover(event.identifier(), event.eventType()));
        } catch (JacksonException e) {
            // Un message illisible ne doit pas bloquer la consommation du topic.
            log.warn("Ignored unreadable identity event: {}", e.getOriginalMessage());
        } catch (IllegalArgumentException e) {
            // Entreprise mal formee : l'evenement est ecarte, il ne doit ni bloquer le topic ni toucher une autre entreprise.
            log.warn("Ignored identity event with an invalid company");
        }
    }
}
