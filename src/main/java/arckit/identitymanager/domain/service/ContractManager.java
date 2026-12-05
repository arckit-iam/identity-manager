// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import arckit.identitymanager.domain.model.Contract;
import arckit.identitymanager.domain.model.ContractType;

/** Gestion des contrats d'une identité (salarié, prestataire...). */
public interface ContractManager {

    List<ContractType> getContractTypes();

    List<Contract> getContracts(String employeeId, String typeName);

    Contract createContract(String employeeId, String typeName, LocalDate startDate, LocalDate endDate,
            Map<String, Object> metadata);

    Contract updateContract(String employeeId, Long contractId, String typeName, LocalDate startDate,
            LocalDate endDate, Map<String, Object> metadata);

    void deleteContract(String employeeId, Long contractId);
}