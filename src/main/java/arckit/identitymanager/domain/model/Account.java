// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import lombok.Data;

/** Compte utilisateur, rattaché à une identité humaine. */
@Data
public class Account {
    Long id;
    String identifier;
    String type;
    /** Annuaire cible où vit le compte (identifiant du catalogue) ; {@code null} : inconnu (compte découvert, ancien compte). */
    String directory;
    /** Matricule de l'identité à laquelle le compte est corrélé ; {@code null} tant qu'il n'est pas rattaché. */
    String identity;
    AccountSource source;
    Map<String, Object> metadata = new HashMap<>();
    /** Premier jour de validité ; {@code null} : le compte est créé immédiatement. */
    LocalDate startDate;
    /** Dernier jour de validité (inclus) ; {@code null} : le compte n'expire pas. */
    LocalDate endDate;
    /**
     * Premier jour où le compte est actif ; {@code null} : actif dès sa création. Une date après la création fait créer le compte
     * désactivé, avec ses droits, jusqu'à ce jour.
     */
    LocalDate enableDate;
    /**
     * Dernier jour où le compte est actif (inclus) ; {@code null} : jamais désactivé avant sa suppression. Entre ce jour et
     * {@link #endDate} le compte est conservé désactivé (période de grâce).
     */
    LocalDate disableDate;
    /** Ordre de création du compte. */
    UUID orderId;
    /** Ordre de suppression planifié à la date de fin, tant qu'il n'est pas exécuté. */
    UUID endOrderId;
    /** Ordre d'activation différée, tant qu'il n'est pas exécuté. */
    UUID enableOrderId;
    /** Ordre de désactivation planifié, tant qu'il n'est pas exécuté. */
    UUID disableOrderId;
    OffsetDateTime createdAt;
}
