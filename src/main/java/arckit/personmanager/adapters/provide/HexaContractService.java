// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.ContractConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.ContractType;
import arckit.personmanager.domain.port.ContractProvider;
import arckit.personmanager.domain.port.ContractTypeCatalog;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.service.ContractManager;
import arckit.personmanager.domain.service.RightsManager;

@Service
public class HexaContractService implements ContractManager {

    private static final int MAX_TEXT = 100;

    private final ContractProvider contractProvider;
    private final IdentityProvider identityProvider;
    private final ContractTypeCatalog catalog;
    private final RightsManager rightsManager;

    @Autowired
    HexaContractService(ContractProvider contractProvider, IdentityProvider identityProvider,
            ContractTypeCatalog catalog, RightsManager rightsManager) {
        this.contractProvider = contractProvider;
        this.identityProvider = identityProvider;
        this.catalog = catalog;
        this.rightsManager = rightsManager;
    }

    @Override
    public List<ContractType> getContractTypes() {
        return catalog.findAll();
    }

    @Override
    public List<Contract> getContracts(String employeeId, String typeName) {
        return contractProvider.findAll(employeeId, typeName);
    }

    @Override
    public List<Contract> findByReference(String source, String reference) {
        String ref = text(reference);
        return ref == null ? List.of() : contractProvider.findByReference(text(source), ref).stream().toList();
    }

    @Override
    public Contract createContract(String employeeId, ContractData data) {
        requireIdentity(employeeId);
        String reference = text(data.reference());
        if (reference == null) {
            throw new InvalidAccountException("The contract reference is required");
        }
        String source = text(data.source());
        if (reference.length() > MAX_TEXT || source != null && source.length() > MAX_TEXT) {
            throw new InvalidAccountException("The contract reference and source are limited to " + MAX_TEXT
                    + " characters");
        }
        if (contractProvider.findByReference(source, reference).isPresent()) {
            throw new ContractConflictException("A contract already carries the reference " + reference
                    + (source == null ? "" : " (source " + source + ")") + ": update it instead");
        }
        Contract contract = new Contract();
        contract.setEmployeeId(employeeId);
        contract.setReference(reference);
        contract.setSource(source);
        contract.setCreatedAt(OffsetDateTime.now());
        return contractProvider.save(fill(contract, data));
    }

    @Override
    public Contract updateContract(String employeeId, Long contractId, ContractData data) {
        Contract contract = find(employeeId, contractId);
        String reference = text(data.reference());
        String source = text(data.source());
        if (reference != null && !reference.equals(contract.getReference())
                || source != null && !source.equals(contract.getSource())) {
            throw new InvalidAccountException("The reference and the source of a contract cannot change: it is the same"
                    + " contract, create another one for a new contract");
        }
        Contract saved = contractProvider.save(fill(contract, data));
        // Les dates du contrat bornent celles de ses assignations : les droits sont recalcules.
        rightsManager.reconcile(employeeId);
        return saved;
    }

    @Override
    public SavedContract saveByReference(String employeeId, ContractData data) {
        requireIdentity(employeeId);
        String reference = text(data.reference());
        if (reference == null) {
            throw new InvalidAccountException("The contract reference is required");
        }
        Contract existing = contractProvider.findByReference(text(data.source()), reference).orElse(null);
        if (existing == null) {
            return new SavedContract(createContract(employeeId, data), true);
        }
        if (!employeeId.equals(existing.getEmployeeId())) {
            throw new ContractConflictException("The contract " + reference + " belongs to another person");
        }
        return new SavedContract(updateContract(employeeId, existing.getId(), data), false);
    }

    @Override
    public void deleteContract(String employeeId, Long contractId) {
        find(employeeId, contractId);
        contractProvider.deleteById(contractId);
        // Ses assignations disparaissent avec lui : les droits qu'elles justifiaient sont retires.
        rightsManager.reconcile(employeeId);
    }

    private Contract fill(Contract contract, ContractData data) {
        String typeName = data.type();
        LocalDate startDate = data.startDate();
        LocalDate endDate = data.endDate();
        Map<String, Object> metadata = data.metadata();
        ContractType type = catalog.findByName(typeName)
                .orElseThrow(() -> new InvalidAccountException("Unknown contract type: " + typeName));
        if (startDate == null) {
            throw new InvalidAccountException("The contract start date is required");
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new InvalidAccountException("The contract end date cannot be before its start date");
        }
        type.validateMetadata(metadata);
        requireNoOverlap(contract, type.name(), startDate, endDate);
        contract.setType(type.name());
        contract.setStartDate(startDate);
        contract.setEndDate(endDate);
        contract.setMetadata(metadata == null ? new HashMap<>() : new HashMap<>(metadata));
        return contract;
    }

    /**
     * Une personne n'a pas deux contrats du même type sur des périodes qui se chevauchent, même partiellement. Un
     * contrat d'un autre type peut courir en même temps ; en modification, le contrat lui-même est ignoré.
     */
    private void requireNoOverlap(Contract contract, String typeName, LocalDate startDate, LocalDate endDate) {
        for (Contract other : contractProvider.findAll(contract.getEmployeeId(), typeName)) {
            boolean sameContract = contract.getId() != null && contract.getId().equals(other.getId());
            if (!sameContract && typeName.equals(other.getType())
                    && Contract.overlaps(startDate, endDate, other.getStartDate(), other.getEndDate())) {
                throw new ContractConflictException("The contract overlaps the existing " + typeName + " contract "
                        + other.getReference() + " (" + period(other) + ")");
            }
        }
    }

    private static String period(Contract contract) {
        return contract.getStartDate() + " - " + (contract.getEndDate() == null ? "open" : contract.getEndDate());
    }

    private Contract find(String employeeId, Long contractId) {
        requireIdentity(employeeId);
        return contractProvider.findById(contractId)
                .filter(contract -> employeeId.equals(contract.getEmployeeId()))
                .orElseThrow(() -> new NotFoundException("The contract does not exist: " + contractId));
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void requireIdentity(String employeeId) {
        if (!identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The identity does not exist: " + employeeId);
        }
    }
}