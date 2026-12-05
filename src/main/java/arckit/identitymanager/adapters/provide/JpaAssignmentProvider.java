// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.port.AssignmentProvider;

@Repository
public class JpaAssignmentProvider implements AssignmentProvider {

    private final JpaAssignmentRepository assignmentRepository;
    private final JpaIdentityRepository identityRepository;

    @Autowired
    public JpaAssignmentProvider(JpaAssignmentRepository assignmentRepository,
            JpaIdentityRepository identityRepository) {
        this.assignmentRepository = assignmentRepository;
        this.identityRepository = identityRepository;
    }

    @Override
    public Assignment save(Assignment assignment) {
        AssignmentEntity entity = assignment.getId() == null ? new AssignmentEntity()
                : assignmentRepository.findById(assignment.getId()).orElseGet(AssignmentEntity::new);
        entity.setIdentityId(identityRepository.findByEmployeeId(assignment.getEmployeeId())
                .orElseThrow(() -> new NotFoundException("The identity does not exist: " + assignment.getEmployeeId()))
                .getId());
        entity.setContractId(assignment.getContractId());
        entity.setSource(assignment.getSource());
        entity.setActivityName(assignment.getActivity());
        entity.setRoleName(assignment.getRole());
        entity.setAccountType(assignment.getAccountType());
        entity.setReason(assignment.getReason());
        entity.setStartDate(assignment.getStartDate());
        entity.setEndDate(assignment.getEndDate());
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(assignment.getCreatedAt() != null ? assignment.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(assignmentRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Assignment> findById(Long id) {
        return assignmentRepository.findById(id).map(this::toDomain);
    }

    @Override
    public List<Assignment> findByEmployee(String employeeId) {
        return identityRepository.findByEmployeeId(employeeId)
                .map(identity -> assignmentRepository.findByIdentityIdOrderById(identity.getId()).stream()
                        .map(this::toDomain).toList())
                .orElse(List.of());
    }

    @Override
    public List<Assignment> findByActivity(String activityName) {
        return assignmentRepository.findByActivityNameOrderById(activityName).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByActivity(String activityName) {
        return assignmentRepository.existsByActivityName(activityName);
    }

    @Override
    public boolean existsByRole(String roleName) {
        return assignmentRepository.existsByRoleName(roleName);
    }

    @Override
    public void deleteById(Long id) {
        assignmentRepository.deleteById(id);
    }

    private Assignment toDomain(AssignmentEntity entity) {
        Assignment assignment = new Assignment();
        assignment.setId(entity.getId());
        assignment.setEmployeeId(identityRepository.findById(entity.getIdentityId())
                .map(IdentityEntity::getEmployeeId).orElse(null));
        assignment.setContractId(entity.getContractId());
        assignment.setSource(entity.getSource());
        assignment.setActivity(entity.getActivityName());
        assignment.setRole(entity.getRoleName());
        assignment.setAccountType(entity.getAccountType());
        assignment.setReason(entity.getReason());
        assignment.setStartDate(entity.getStartDate());
        assignment.setEndDate(entity.getEndDate());
        assignment.setCreatedAt(entity.getCreatedAt());
        return assignment;
    }
}
