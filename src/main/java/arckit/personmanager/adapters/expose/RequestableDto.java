// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.List;

import arckit.personmanager.domain.service.RequestManager.Requestable;

/**
 * Droit que l'on peut demander. {@code kind} vaut {@code ROLE} ou {@code ACTIVITY} ; {@code accountType} est le type de
 * compte que délivre le rôle (absent : à choisir parmi {@code accountTypes}) ; {@code validationLevels} liste dans
 * l'ordre ceux qui valident la demande. Les groupes d'annuaire ne sont pas exposés.
 */
public record RequestableDto(String kind, String name, String description, String scope, String accountType,
        List<String> accountTypes, List<String> validationLevels) {

    static RequestableDto of(Requestable requestable) {
        return new RequestableDto(requestable.kind(), requestable.name(), requestable.description(),
                requestable.scope(), requestable.accountType(), requestable.accountTypes(),
                requestable.validationLevels().stream().map(Enum::name).toList());
    }
}
