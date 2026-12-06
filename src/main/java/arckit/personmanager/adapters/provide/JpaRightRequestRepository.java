// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaRightRequestRepository extends JpaRepository<RightRequestEntity, Long> {

    List<RightRequestEntity> findByStatusOrderByCreatedAtDesc(String status);

    List<RightRequestEntity> findAllByOrderByCreatedAtDesc();

    Optional<RightRequestEntity> findFirstByStatusAndDriftSystemIgnoreCaseAndDriftEntitlementIgnoreCaseAndDriftMemberIgnoreCase(
            String status, String system, String entitlement, String member);
}
