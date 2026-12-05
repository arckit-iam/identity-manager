// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaAssignmentRepository extends JpaRepository<AssignmentEntity, Long> {

    List<AssignmentEntity> findByIdentityIdOrderById(Long identityId);

    List<AssignmentEntity> findByActivityNameOrderById(String activityName);

    boolean existsByActivityName(String activityName);

    boolean existsByRoleName(String roleName);
}
