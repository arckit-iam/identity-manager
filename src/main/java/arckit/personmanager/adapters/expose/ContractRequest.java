// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.time.LocalDate;
import java.util.Map;

import arckit.personmanager.domain.service.ContractManager.ContractData;

/**
 * Corps d'un contrat. {@code reference} (identifiant métier donné par le système d'origine) est obligatoire à la
 * création et ne change plus ; {@code source} nomme ce système (RH, achats...).
 */
public record ContractRequest(String type, String reference, String source, LocalDate startDate, LocalDate endDate,
        Map<String, Object> metadata) {

    ContractData toData() {
        return new ContractData(type, reference, source, startDate, endDate, metadata);
    }
}