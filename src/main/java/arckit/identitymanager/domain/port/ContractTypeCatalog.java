// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.ContractType;

/** Types de contrat connus, définis par la configuration du déploiement. */
public interface ContractTypeCatalog {

    List<ContractType> findAll();

    Optional<ContractType> findByName(String name);
}