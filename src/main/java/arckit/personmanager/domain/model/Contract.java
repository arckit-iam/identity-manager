// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

import lombok.Data;

/**
 * Contrat d'une identité : un type configurable, une période et des métadonnées propres au type. Son identifiant
 * métier est la {@code reference} que lui donne son système d'origine ({@code source} : RH, achats...) ; prolonger ou
 * raccourcir le contrat change ses dates, jamais sa référence.
 */
@Data
public class Contract {
    Long id;
    String employeeId;
    String reference;
    String source;
    String type;
    LocalDate startDate;
    LocalDate endDate;
    Map<String, Object> metadata = new HashMap<>();
    OffsetDateTime createdAt;

    /**
     * Les deux périodes ont-elles au moins un jour en commun ? Les bornes sont incluses et une fin absente est
     * sans limite : deux contrats qui se touchent (fin le 30, début le 30), se recouvrent en biseau (l'un commence
     * avant la fin de l'autre) ou dont l'un contient l'autre se chevauchent ; un contrat qui débute le lendemain
     * de la fin du précédent ne chevauche pas.
     */
    public static boolean overlaps(LocalDate startA, LocalDate endA, LocalDate startB, LocalDate endB) {
        boolean aStartsBeforeBEnds = endB == null || !startA.isAfter(endB);
        boolean bStartsBeforeAEnds = endA == null || !startB.isAfter(endA);
        return aStartsBeforeBEnds && bStartsBeforeAEnds;
    }
}