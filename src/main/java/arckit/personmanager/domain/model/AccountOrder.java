// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ordre de provisioning d'un compte, identifié par le manager (idempotent) et exécuté à {@code executeAt}.
 * Le manager désigne l'annuaire cible ({@code targetSystem}) mais ignore le rangement dans cet annuaire : il transmet
 * seulement le type de compte. Un {@code targetSystem} nul laisse l'annuaire par défaut du déploiement.
 * {@code enabled} n'a de sens que pour une création : {@code false} demande un compte créé désactivé.
 * {@code routing} (création seulement) donne à l'agent de quoi remettre les identifiants du compte : entreprise
 * ({@code tenant}) et adresses de destination ({@code email}, {@code temporaryEmail}, {@code managerEmail}). Il ne
 * contient jamais de secret.
 */
public record AccountOrder(
        UUID id,
        Action action,
        String identifier,
        String accountType,
        String identity,
        Map<String, Object> metadata,
        OffsetDateTime executeAt,
        String correlationId,
        String targetSystem,
        boolean enabled,
        Map<String, String> routing) {

    public enum Action {
        CREATE, DELETE, ENABLE, DISABLE
    }

    /** Clés de {@code routing} : noms des attributs lus par les agents ; l'agent ne les écrit jamais dans l'annuaire. */
    public static final String TENANT = "arc.tenant";
    public static final String NOTIFY_EMAIL = "arc.notify.email";
    public static final String NOTIFY_TEMPORARY_EMAIL = "arc.notify.temporaryEmail";
    public static final String NOTIFY_MANAGER_EMAIL = "arc.notify.managerEmail";

    public AccountOrder {
        routing = routing == null ? Map.of() : Map.copyOf(routing);
    }

    public AccountOrder(UUID id, Action action, String identifier, String accountType, String identity,
            Map<String, Object> metadata, OffsetDateTime executeAt, String correlationId, String targetSystem,
            boolean enabled) {
        this(id, action, identifier, accountType, identity, metadata, executeAt, correlationId, targetSystem, enabled,
                Map.of());
    }

    public AccountOrder(UUID id, Action action, String identifier, String accountType, String identity,
            Map<String, Object> metadata, OffsetDateTime executeAt, String correlationId) {
        this(id, action, identifier, accountType, identity, metadata, executeAt, correlationId, null, true);
    }

    public AccountOrder(UUID id, Action action, String identifier, String accountType, String identity,
            Map<String, Object> metadata, OffsetDateTime executeAt, String correlationId, String targetSystem) {
        this(id, action, identifier, accountType, identity, metadata, executeAt, correlationId, targetSystem, true);
    }

    public static AccountOrder of(UUID id, Action action, Account account, OffsetDateTime executeAt,
            String correlationId) {
        return of(id, action, account, executeAt, correlationId, true);
    }

    public static AccountOrder of(UUID id, Action action, Account account, OffsetDateTime executeAt,
            String correlationId, boolean enabled) {
        return of(id, action, account, executeAt, correlationId, enabled, Map.of());
    }

    public static AccountOrder of(UUID id, Action action, Account account, OffsetDateTime executeAt,
            String correlationId, boolean enabled, Map<String, String> routing) {
        Map<String, Object> metadata = account.getMetadata() == null ? Map.of()
                : new HashMap<>(account.getMetadata());
        return new AccountOrder(id, action, account.getIdentifier(), account.getType(), account.getIdentity(),
                metadata, executeAt, correlationId, account.getDirectory(), enabled, routing);
    }
}
