// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaDirectoryMembershipRepository extends JpaRepository<DirectoryMembershipEntity, Long> {

    Optional<DirectoryMembershipEntity> findBySystemIgnoreCaseAndMemberIgnoreCaseAndEntitlementIgnoreCase(
            String system, String member, String entitlement);
}
