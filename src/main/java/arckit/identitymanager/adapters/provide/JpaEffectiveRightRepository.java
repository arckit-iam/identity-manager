// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaEffectiveRightRepository extends JpaRepository<EffectiveRightEntity, Long> {

    List<EffectiveRightEntity> findByIdentityIdOrderByRoleNameAscAccountTypeAscStartDateAsc(Long identityId);
}
