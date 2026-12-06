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

    /** Résultat de {@link #saveByReference} : le contrat, et s'il vient d'être créé. */
    record SavedContract(Contract contract, boolean created) {
    }

    /**
     * Crée le contrat s'il n'existe pas, sinon le met à jour : c'est le point d'entrée d'une synchronisation RH ou
     * achats, qui ne connaît que l'identifiant métier (source et référence).
     *
     * @throws arckit.personmanager.domain.exception.ContractConflictException si la référence est celle d'un contrat
     *         d'une autre personne
     */
    SavedContract saveByReference(String employeeId, ContractData data);

    void deleteContract(String employeeId, Long contractId);
}
