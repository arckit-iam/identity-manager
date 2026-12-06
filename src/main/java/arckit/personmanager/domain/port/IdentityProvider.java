// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.personmanager.domain.model.Identity;

public interface IdentityProvider {

    Identity save(Identity identity);

    Optional<Identity> findByEmployeeId(String employeeId);

    boolean existsByEmployeeId(String employeeId);

    List<Identity> findAll();

    void deleteByEmployeeId(String employeeId);
}
