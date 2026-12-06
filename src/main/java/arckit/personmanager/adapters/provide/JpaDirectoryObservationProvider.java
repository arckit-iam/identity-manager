// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import arckit.personmanager.domain.model.EntitlementTreatment;
import arckit.personmanager.domain.model.ObservedEntitlement;
import arckit.personmanager.domain.model.ObservedMembership;
import arckit.personmanager.domain.port.DirectoryObservationProvider;

@Repository
public class JpaDirectoryObservationProvider implements DirectoryObservationProvider {

    private final JpaDirectoryEntitlementRepository entitlements;
    private final JpaDirectoryMembershipRepository memberships;

    @Autowired
    public JpaDirectoryObservationProvider(JpaDirectoryEntitlementRepository entitlements,
            JpaDirectoryMembershipRepository memberships) {
        this.entitlements = entitlements;
        this.memberships = memberships;
    }

    @Override
    public Optional<ObservedEntitlement> findEntitlement(String system, String name) {
        return entitlements.findBySystemIgnoreCaseAndNameIgnoreCase(system, name).map(this::toDomain);
    }

    @Override
    public ObservedEntitlement save(ObservedEntitlement entitlement) {
        DirectoryEntitlementEntity entity = entitlement.getId() == null ? new DirectoryEntitlementEntity()
                : entitlements.findById(entitlement.getId()).orElseGet(DirectoryEntitlementEntity::new);
        entity.setSystem(entitlement.getSystem());
        entity.setName(entitlement.getName());
        entity.setDisplayName(entitlement.getDisplayName());
        entity.setExternalId(entitlement.getExternalId());
        entity.setType(entitlement.getType());
        entity.setOrigin(entitlement.getOrigin());
        entity.setDeleted(entitlement.isDeleted());
        entity.setLastEventId(entitlement.getLastEventId());
        entity.setLastEventType(entitlement.getLastEventType());
        entity.setLastEventAt(entitlement.getLastEventAt());
        entity.setFirstSeenAt(entitlement.getFirstSeenAt());
        entity.setTreatment(entitlement.getTreatment() == null ? null : entitlement.getTreatment().name());
        entity.setProduct(entitlement.getProduct());
        entity.setTreatedAt(entitlement.getTreatedAt());
        return toDomain(entitlements.saveAndFlush(entity));
    }

    @Override
    public List<ObservedEntitlement> findAllEntitlements() {
        return entitlements.findAll(Sort.by("name")).stream().map(this::toDomain).toList();
    }

    @Override
    public Optional<ObservedMembership> findMembership(String system, String member, String entitlement) {
        return memberships.findBySystemIgnoreCaseAndMemberIgnoreCaseAndEntitlementIgnoreCase(system, member,
                entitlement).map(this::toDomain);
    }

    @Override
    public ObservedMembership save(ObservedMembership membership) {
        DirectoryMembershipEntity entity = membership.getId() == null ? new DirectoryMembershipEntity()
                : memberships.findById(membership.getId()).orElseGet(DirectoryMembershipEntity::new);
        entity.setSystem(membership.getSystem());
        entity.setMember(membership.getMember());
        entity.setMemberDisplayName(membership.getMemberDisplayName());
        entity.setEntitlement(membership.getEntitlement());
        entity.setOrigin(membership.getOrigin());
        entity.setPresent(membership.isPresent());
        entity.setLastEventId(membership.getLastEventId());
        entity.setLastEventType(membership.getLastEventType());
        entity.setLastEventAt(membership.getLastEventAt());
        entity.setExceptionReason(membership.getExceptionReason());
        entity.setExceptionBy(membership.getExceptionBy());
        entity.setExceptionAt(membership.getExceptionAt());
        return toDomain(memberships.saveAndFlush(entity));
    }

    @Override
    public List<ObservedMembership> findAllMemberships() {
        return memberships.findAll(Sort.by("entitlement", "member")).stream().map(this::toDomain).toList();
    }

    private ObservedEntitlement toDomain(DirectoryEntitlementEntity entity) {
        ObservedEntitlement entitlement = new ObservedEntitlement();
        entitlement.setId(entity.getId());
        entitlement.setSystem(entity.getSystem());
        entitlement.setName(entity.getName());
        entitlement.setDisplayName(entity.getDisplayName());
        entitlement.setExternalId(entity.getExternalId());
        entitlement.setType(entity.getType());
        entitlement.setOrigin(entity.getOrigin());
        entitlement.setDeleted(entity.isDeleted());
        entitlement.setLastEventId(entity.getLastEventId());
        entitlement.setLastEventType(entity.getLastEventType());
        entitlement.setLastEventAt(entity.getLastEventAt());
        entitlement.setFirstSeenAt(entity.getFirstSeenAt());
        entitlement.setTreatment(entity.getTreatment() == null ? null : EntitlementTreatment.valueOf(entity.getTreatment()));
        entitlement.setProduct(entity.getProduct());
        entitlement.setTreatedAt(entity.getTreatedAt());
        return entitlement;
    }

    private ObservedMembership toDomain(DirectoryMembershipEntity entity) {
        ObservedMembership membership = new ObservedMembership();
        membership.setId(entity.getId());
        membership.setSystem(entity.getSystem());
        membership.setMember(entity.getMember());
        membership.setMemberDisplayName(entity.getMemberDisplayName());
        membership.setEntitlement(entity.getEntitlement());
        membership.setOrigin(entity.getOrigin());
        membership.setPresent(entity.isPresent());
        membership.setLastEventId(entity.getLastEventId());
        membership.setLastEventType(entity.getLastEventType());
        membership.setLastEventAt(entity.getLastEventAt());
        membership.setExceptionReason(entity.getExceptionReason());
        membership.setExceptionBy(entity.getExceptionBy());
        membership.setExceptionAt(entity.getExceptionAt());
        return membership;
    }
}
