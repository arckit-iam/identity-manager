// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JpaContractRepository
        extends JpaRepository<ContractEntity, Long>, JpaSpecificationExecutor<ContractEntity> {

    Optional<ContractEntity> findBySourceAndReference(String source, String reference);
}