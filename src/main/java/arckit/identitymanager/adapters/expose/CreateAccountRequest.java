// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import java.time.LocalDate;
import java.util.Map;

/**
 * Corps de création d'un compte ; {@code type} et {@code identity} sont déduits de l'identifiant s'ils sont absents.
 * {@code startDate} et {@code endDate} (dernier jour inclus) planifient la création et la suppression ;
 * {@code enableDate} (premier jour actif) diffère l'activation, {@code disableDate} (dernier jour actif) planifie la
 * désactivation avant la suppression.
 */
public record CreateAccountRequest(String identifier, String type, String identity, Map<String, Object> metadata,
        LocalDate startDate, LocalDate enableDate, LocalDate disableDate, LocalDate endDate) {

    public CreateAccountRequest(String identifier, String type, String identity, Map<String, Object> metadata,
            LocalDate startDate, LocalDate endDate) {
        this(identifier, type, identity, metadata, startDate, null, null, endDate);
    }
}
