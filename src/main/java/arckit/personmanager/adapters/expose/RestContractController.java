// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import arckit.personmanager.adapters.tenancy.RequiresFeature;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.service.ContractManager;
import arckit.personmanager.domain.service.IdentityManager;

@RequiresFeature("contracts")
@RestController
public class RestContractController {

    private final ContractManager contractManager;
    private final IdentityManager identityManager;
    private final DtoMapper mapper;

    @Autowired
    public RestContractController(ContractManager contractManager, IdentityManager identityManager,
            DtoMapper mapper) {
        this.contractManager = contractManager;
        this.identityManager = identityManager;
        this.mapper = mapper;
    }

    @GetMapping("/contract-types")
    public List<ContractTypeDto> getContractTypes() {
        return contractManager.getContractTypes().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/contracts")
    public List<ContractDto> getContracts(@RequestParam(required = false) String identity,
            @RequestParam(required = false) String type, @RequestParam(required = false) String reference,
            @RequestParam(required = false) String source) {
        if (reference != null) {
            // Recherche par identifiant métier. Sans source : toutes les sources ; source vide : les contrats sans source.
            List<Contract> found = source == null
                    ? contractManager.getContracts(identity, type).stream()
                            .filter(c -> reference.trim().equals(c.getReference())).toList()
                    : contractManager.findByReference(source, reference);
            return found.stream().filter(c -> identity == null || identity.equals(c.getEmployeeId()))
                    .filter(c -> type == null || type.equals(c.getType())).map(mapper::toDto).toList();
        }
        return contractManager.getContracts(identity, type).stream().map(mapper::toDto).toList();
    }

    @GetMapping("/persons/{employeeId}/contracts")
    public List<ContractDto> getIdentityContracts(@PathVariable String employeeId) {
        identityManager.getIdentity(employeeId);
        return contractManager.getContracts(employeeId, null).stream().map(mapper::toDto).toList();
    }

    @PostMapping("/persons/{employeeId}/contracts")
    public ResponseEntity<ContractDto> createContract(@PathVariable String employeeId,
            @RequestBody ContractRequest request) {
        ContractDto created = mapper.toDto(contractManager.createContract(employeeId, request.toData()));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** Synchronisation par identifiant métier : 201 si le contrat est créé, 200 s'il est mis à jour. */
    @PutMapping("/persons/{employeeId}/contracts")
    public ResponseEntity<ContractDto> saveContractByReference(@PathVariable String employeeId,
            @RequestBody ContractRequest request) {
        ContractManager.SavedContract saved = contractManager.saveByReference(employeeId, request.toData());
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(mapper.toDto(saved.contract()));
    }

    @PutMapping("/persons/{employeeId}/contracts/{contractId}")
    public ContractDto updateContract(@PathVariable String employeeId, @PathVariable Long contractId,
            @RequestBody ContractRequest request) {
        return mapper.toDto(contractManager.updateContract(employeeId, contractId, request.toData()));
    }

    @DeleteMapping("/persons/{employeeId}/contracts/{contractId}")
    public ResponseEntity<Void> deleteContract(@PathVariable String employeeId, @PathVariable Long contractId) {
        contractManager.deleteContract(employeeId, contractId);
        return ResponseEntity.noContent().build();
    }
}