// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaTeamRepository extends JpaRepository<TeamEntity, Long> {

    Optional<TeamEntity> findByName(String name);

    boolean existsByName(String name);

    boolean existsByParentId(Long parentId);

    @Query("select t from TeamEntity t where :identityId member of t.memberIds "
            + "or :identityId member of t.managerIds order by t.name")
    List<TeamEntity> findByPerson(@Param("identityId") Long identityId);
}
