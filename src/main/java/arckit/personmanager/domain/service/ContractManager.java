// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.ContractType;

/** Gestion des contrats d'une identité (salarié, prestataire...). */
public interface ContractManager {

    /**
     * Contenu d'un contrat.
     *
     * @param reference identifiant métier, donné par le système d'origine ; obligatoire à la création, immuable
     *        ensuite (en modification, {@code null} : inchangé)
     * @param source système d'origine (RH, achats...) ; facultatif, immuable lui aussi
     */
    record ContractData(String type, String reference, String source, LocalDate startDate, LocalDate endDate,
            Map<String, Object> metadata) {
    }

    List<ContractType> getContractTypes();

    List<Contract> getContracts(String employeeId, String typeName);

    /** Contrat portant cette référence ; vide s'il n'existe pas. */
    List<Contract> findByReference(String source, String reference);

    /** @throws arckit.personmanager.domain.exception.ContractConflictException si la référence existe déjà ou si la
     *         période chevauche un contrat du même type de la personne */
    Contract createContract(String employeeId, ContractData data);

    /** Prolonge, raccourcit ou corrige le contrat : c'est toujours le même contrat, sa référence ne change pas. */
    Contract updateContract(String employeeId, Long contractId, ContractData data);

    void deleteContract(String employeeId, Long contractId);
}
