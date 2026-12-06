// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.EffectiveRight;
import arckit.identitymanager.domain.port.EffectiveRightProvider;

@Repository
public class JpaEffectiveRightProvider implements EffectiveRightProvider {

    private final JpaEffectiveRightRepository rightRepository;
    private final JpaIdentityRepository identityRepository;

    @Autowired
    public JpaEffectiveRightProvider(JpaEffectiveRightRepository rightRepository,
            JpaIdentityRepository identityRepository) {
        this.rightRepository = rightRepository;
        this.identityRepository = identityRepository;
    }

    @Override
    public EffectiveRight save(EffectiveRight right) {
        EffectiveRightEntity entity = right.getId() == null ? new EffectiveRightEntity()
                : rightRepository.findById(right.getId()).orElseGet(EffectiveRightEntity::new);
        entity.setIdentityId(identityRepository.findByEmployeeId(right.getEmployeeId())
                .orElseThrow(() -> new NotFoundException("The identity does not exist: " + right.getEmployeeId()))
                .getId());
        entity.setRoleName(right.getRole());
        entity.setAccountType(right.getAccountType());
        entity.setAccountIdentifier(right.getAccount());
        entity.setStartDate(right.getStartDate());
        entity.setEndDate(right.getEndDate());
        entity.setAddOrderIds(new ArrayList<>(right.getAddOrderIds()));
        entity.setRemoveOrderIds(new ArrayList<>(right.getRemoveOrderIds()));
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(right.getCreatedAt() != null ? right.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(rightRepository.saveAndFlush(entity), right.getEmployeeId());
    }

    @Override
    public List<EffectiveRight> findByEmployee(String employeeId) {
        return identityRepository.findByEmployeeId(employeeId)
                .map(identity -> rightRepository
                        .findByIdentityIdOrderByRoleNameAscAccountTypeAscStartDateAsc(identity.getId()).stream()
                        .map(entity -> toDomain(entity, employeeId)).toList())
                .orElse(List.of());
    }

    @Override
    public List<EffectiveRight> findAll() {
        Map<Long, String> employees = new HashMap<>();
        identityRepository.findAll().forEach(identity -> employees.put(identity.getId(), identity.getEmployeeId()));
        return rightRepository.findAll().stream()
                .filter(entity -> employees.containsKey(entity.getIdentityId()))
                .map(entity -> toDomain(entity, employees.get(entity.getIdentityId())))
                .toList();
    }

    @Override
    public void deleteById(Long id) {
        rightRepository.deleteById(id);
    }

    private EffectiveRight toDomain(EffectiveRightEntity entity, String employeeId) {
        EffectiveRight right = new EffectiveRight();
        right.setId(entity.getId());
        right.setEmployeeId(employeeId);
        right.setRole(entity.getRoleName());
        right.setAccountType(entity.getAccountType());
        right.setAccount(entity.getAccountIdentifier());
        right.setStartDate(entity.getStartDate());
        right.setEndDate(entity.getEndDate());
        right.setAddOrderIds(entity.getAddOrderIds() == null ? new ArrayList<>()
                : new ArrayList<>(entity.getAddOrderIds()));
        right.setRemoveOrderIds(entity.getRemoveOrderIds() == null ? new ArrayList<>()
                : new ArrayList<>(entity.getRemoveOrderIds()));
        right.setCreatedAt(entity.getCreatedAt());
        return right;
    }
}
