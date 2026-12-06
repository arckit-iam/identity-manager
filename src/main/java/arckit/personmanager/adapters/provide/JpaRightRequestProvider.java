// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import arckit.personmanager.domain.model.RequestDecision;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;
import arckit.personmanager.domain.model.ValidationLevel;
import arckit.personmanager.domain.port.RightRequestProvider;

@Repository
public class JpaRightRequestProvider implements RightRequestProvider {

    private final JpaRightRequestRepository repository;

    @Autowired
    public JpaRightRequestProvider(JpaRightRequestRepository repository) {
        this.repository = repository;
    }

    @Override
    public RightRequest save(RightRequest request) {
        RightRequestEntity entity = request.getId() == null ? new RightRequestEntity()
                : repository.findById(request.getId()).orElseGet(RightRequestEntity::new);
        entity.setEmployeeId(request.getEmployeeId());
        entity.setContractId(request.getContractId());
        entity.setActivityName(request.getActivity());
        entity.setRoleName(request.getRole());
        entity.setAccountType(request.getAccountType());
        entity.setReason(request.getReason());
        entity.setStartDate(request.getStartDate());
        entity.setEndDate(request.getEndDate());
        entity.setStatus(request.getStatus().name());
        entity.setRequestedBy(request.getRequestedBy());
        entity.setLevels(request.getLevels().isEmpty() ? null
                : request.getLevels().stream().map(ValidationLevel::name).collect(Collectors.joining(",")));
        entity.setLevelIndex(request.getLevelIndex());
        entity.setDriftSystem(request.getDriftSystem());
        entity.setDriftEntitlement(request.getDriftEntitlement());
        entity.setDriftMember(request.getDriftMember());
        entity.setAssignmentId(request.getAssignmentId());
        entity.setCreatedAt(request.getCreatedAt());
        entity.setDecidedAt(request.getDecidedAt());
        entity.getDecisions().clear();
        request.getDecisions().forEach(d -> entity.getDecisions().add(new RightRequestDecisionEmbeddable(
                d.level().name(), d.decidedBy(), d.approved(), d.comment(), d.decidedAt())));
        return toDomain(repository.saveAndFlush(entity));
    }

    @Override
    public Optional<RightRequest> findById(Long id) {
        return repository.findById(id).map(this::toDomain);
    }

    @Override
    public List<RightRequest> findAll(RequestStatus status) {
        return (status == null ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status.name())).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<RightRequest> findPendingByDrift(String system, String entitlement, String member) {
        return repository
                .findFirstByStatusAndDriftSystemIgnoreCaseAndDriftEntitlementIgnoreCaseAndDriftMemberIgnoreCase(
                        RequestStatus.PENDING.name(), system, entitlement, member)
                .map(this::toDomain);
    }

    private RightRequest toDomain(RightRequestEntity entity) {
        RightRequest request = new RightRequest();
        request.setId(entity.getId());
        request.setEmployeeId(entity.getEmployeeId());
        request.setContractId(entity.getContractId());
        request.setActivity(entity.getActivityName());
        request.setRole(entity.getRoleName());
        request.setAccountType(entity.getAccountType());
        request.setReason(entity.getReason());
        request.setStartDate(entity.getStartDate());
        request.setEndDate(entity.getEndDate());
        request.setStatus(RequestStatus.valueOf(entity.getStatus()));
        request.setRequestedBy(entity.getRequestedBy());
        request.setLevels(entity.getLevels() == null || entity.getLevels().isBlank() ? new ArrayList<>()
                : new ArrayList<>(Arrays.stream(entity.getLevels().split(",")).map(ValidationLevel::valueOf).toList()));
        request.setLevelIndex(entity.getLevelIndex());
        request.setDriftSystem(entity.getDriftSystem());
        request.setDriftEntitlement(entity.getDriftEntitlement());
        request.setDriftMember(entity.getDriftMember());
        request.setAssignmentId(entity.getAssignmentId());
        request.setCreatedAt(entity.getCreatedAt());
        request.setDecidedAt(entity.getDecidedAt());
        request.setDecisions(new ArrayList<>(entity.getDecisions().stream()
                .map(d -> new RequestDecision(ValidationLevel.valueOf(d.getLevel()), d.getDecidedBy(), d.isApproved(),
                        d.getComment(), d.getDecidedAt()))
                .toList()));
        return request;
    }
}
