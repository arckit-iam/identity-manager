// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.model.ObservedMembership;

class JpaDirectoryObservationProviderTest {

    private static final OffsetDateTime AT = OffsetDateTime.parse("2026-03-01T10:00:00Z");

    private JpaDirectoryEntitlementRepository entitlements;
    private JpaDirectoryMembershipRepository memberships;
    private JpaDirectoryObservationProvider provider;

    @BeforeEach
    void setUp() {
        entitlements = mock(JpaDirectoryEntitlementRepository.class);
        memberships = mock(JpaDirectoryMembershipRepository.class);
        provider = new JpaDirectoryObservationProvider(entitlements, memberships);
    }

    private DirectoryEntitlementEntity entitlementEntity() {
        DirectoryEntitlementEntity entity = new DirectoryEntitlementEntity();
        entity.setId(4L);
        entity.setSystem("ad://DC01");
        entity.setName("GG-Compta");
        entity.setDisplayName("Compta");
        entity.setExternalId("guid-1");
        entity.setType("group");
        entity.setOrigin("external");
        entity.setDeleted(true);
        entity.setLastEventId("evt-1");
        entity.setLastEventType("DELETED");
        entity.setLastEventAt(AT);
        entity.setFirstSeenAt(AT.minusDays(1));
        return entity;
    }

    private DirectoryMembershipEntity membershipEntity() {
        DirectoryMembershipEntity entity = new DirectoryMembershipEntity();
        entity.setId(9L);
        entity.setSystem("ad://DC01");
        entity.setMember("CN=Jean,OU=Users");
        entity.setMemberDisplayName("Jean");
        entity.setEntitlement("GG-Compta");
        entity.setOrigin("arc-agent");
        entity.setPresent(true);
        entity.setLastEventId("evt-2");
        entity.setLastEventType("ADDED");
        entity.setLastEventAt(AT);
        return entity;
    }

    @Test
    void findEntitlementMapsTheEntityToTheDomain() {
        when(entitlements.findBySystemIgnoreCaseAndNameIgnoreCase("ad://DC01", "gg-compta"))
                .thenReturn(Optional.of(entitlementEntity()));

        ObservedEntitlement found = provider.findEntitlement("ad://DC01", "gg-compta").orElseThrow();

        assertEquals(4L, found.getId());
        assertEquals("GG-Compta", found.getName());
        assertEquals("Compta", found.getDisplayName());
        assertEquals("guid-1", found.getExternalId());
        assertEquals("group", found.getType());
        assertEquals("external", found.getOrigin());
        assertTrue(found.isDeleted());
        assertEquals("evt-1", found.getLastEventId());
        assertEquals("DELETED", found.getLastEventType());
        assertEquals(AT, found.getLastEventAt());
        assertEquals(AT.minusDays(1), found.getFirstSeenAt());
    }

    @Test
    void findEntitlementIsEmptyWhenUnknown() {
        when(entitlements.findBySystemIgnoreCaseAndNameIgnoreCase("ad://DC01", "x")).thenReturn(Optional.empty());

        assertTrue(provider.findEntitlement("ad://DC01", "x").isEmpty());
    }

    @Test
    void theTreatmentOfAnEntitlementIsMappedBothWays() {
        DirectoryEntitlementEntity entity = entitlementEntity();
        entity.setTreatment("PRODUCT");
        entity.setProduct("Compta");
        entity.setTreatedAt(AT);
        when(entitlements.findBySystemIgnoreCaseAndNameIgnoreCase("ad://DC01", "gg-compta"))
                .thenReturn(Optional.of(entity));
        when(entitlements.findById(4L)).thenReturn(Optional.of(entity));
        when(entitlements.saveAndFlush(any(DirectoryEntitlementEntity.class))).thenAnswer(i -> i.getArgument(0));

        ObservedEntitlement found = provider.findEntitlement("ad://DC01", "gg-compta").orElseThrow();
        assertEquals(arckit.identitymanager.domain.model.EntitlementTreatment.PRODUCT, found.getTreatment());
        assertEquals("Compta", found.getProduct());
        assertEquals(AT, found.getTreatedAt());

        found.setTreatment(arckit.identitymanager.domain.model.EntitlementTreatment.TRANSVERSAL);
        found.setProduct(null);
        ObservedEntitlement saved = provider.save(found);
        assertEquals(arckit.identitymanager.domain.model.EntitlementTreatment.TRANSVERSAL, saved.getTreatment());
        assertEquals("TRANSVERSAL", entity.getTreatment());
        assertEquals(null, entity.getProduct());

        found.setTreatment(null);
        provider.save(found);
        assertEquals(null, entity.getTreatment());
    }

    @Test
    void newEntitlementIsCreatedFromTheDomain() {
        when(entitlements.saveAndFlush(any(DirectoryEntitlementEntity.class))).thenAnswer(i -> i.getArgument(0));
        ObservedEntitlement entitlement = new ObservedEntitlement();
        entitlement.setSystem("ad://DC01");
        entitlement.setName("GG-RH");
        entitlement.setOrigin("arc-agent");
        entitlement.setLastEventAt(AT);
        entitlement.setFirstSeenAt(AT);

        ObservedEntitlement saved = provider.save(entitlement);

        assertEquals("GG-RH", saved.getName());
        assertEquals("arc-agent", saved.getOrigin());
        assertFalse(saved.isDeleted());
        assertEquals(AT, saved.getFirstSeenAt());
    }

    @Test
    void existingEntitlementIsUpdatedInPlace() {
        DirectoryEntitlementEntity entity = entitlementEntity();
        when(entitlements.findById(4L)).thenReturn(Optional.of(entity));
        when(entitlements.saveAndFlush(entity)).thenReturn(entity);
        ObservedEntitlement entitlement = new ObservedEntitlement();
        entitlement.setId(4L);
        entitlement.setSystem("ad://DC01");
        entitlement.setName("GG-Compta");
        entitlement.setDeleted(false);
        entitlement.setLastEventType("MODIFIED");

        ObservedEntitlement saved = provider.save(entitlement);

        assertFalse(saved.isDeleted());
        assertEquals("MODIFIED", saved.getLastEventType());
        verify(entitlements).saveAndFlush(entity);
    }

    @Test
    void unknownEntitlementIdFallsBackToANewEntity() {
        when(entitlements.findById(77L)).thenReturn(Optional.empty());
        when(entitlements.saveAndFlush(any(DirectoryEntitlementEntity.class))).thenAnswer(i -> i.getArgument(0));
        ObservedEntitlement entitlement = new ObservedEntitlement();
        entitlement.setId(77L);
        entitlement.setSystem("ad://DC01");
        entitlement.setName("GG-Ops");

        assertEquals("GG-Ops", provider.save(entitlement).getName());
    }

    @Test
    void allEntitlementsAreReadSortedByName() {
        when(entitlements.findAll(Sort.by("name"))).thenReturn(List.of(entitlementEntity()));

        List<ObservedEntitlement> all = provider.findAllEntitlements();

        assertEquals(1, all.size());
        assertEquals("GG-Compta", all.get(0).getName());
    }

    @Test
    void findMembershipMapsTheEntityToTheDomain() {
        when(memberships.findBySystemIgnoreCaseAndMemberIgnoreCaseAndEntitlementIgnoreCase("ad://DC01",
                "cn=jean,ou=users", "gg-compta")).thenReturn(Optional.of(membershipEntity()));

        ObservedMembership found = provider.findMembership("ad://DC01", "cn=jean,ou=users", "gg-compta")
                .orElseThrow();

        assertEquals(9L, found.getId());
        assertEquals("CN=Jean,OU=Users", found.getMember());
        assertEquals("Jean", found.getMemberDisplayName());
        assertEquals("GG-Compta", found.getEntitlement());
        assertEquals("arc-agent", found.getOrigin());
        assertTrue(found.isPresent());
        assertEquals("evt-2", found.getLastEventId());
        assertEquals("ADDED", found.getLastEventType());
        assertEquals(AT, found.getLastEventAt());
    }

    @Test
    void newMembershipIsCreatedFromTheDomain() {
        when(memberships.saveAndFlush(any(DirectoryMembershipEntity.class))).thenAnswer(i -> i.getArgument(0));
        ObservedMembership membership = new ObservedMembership();
        membership.setSystem("ad://DC01");
        membership.setMember("CN=Paul,OU=Users");
        membership.setEntitlement("GG-RH");
        membership.setPresent(true);
        membership.setOrigin("external");

        ObservedMembership saved = provider.save(membership);

        assertEquals("CN=Paul,OU=Users", saved.getMember());
        assertTrue(saved.isPresent());
        assertEquals("external", saved.getOrigin());
    }

    @Test
    void existingMembershipIsUpdatedInPlace() {
        DirectoryMembershipEntity entity = membershipEntity();
        when(memberships.findById(9L)).thenReturn(Optional.of(entity));
        when(memberships.saveAndFlush(entity)).thenReturn(entity);
        ObservedMembership membership = new ObservedMembership();
        membership.setId(9L);
        membership.setSystem("ad://DC01");
        membership.setMember("CN=Jean,OU=Users");
        membership.setEntitlement("GG-Compta");
        membership.setPresent(false);

        assertFalse(provider.save(membership).isPresent());
        verify(memberships).saveAndFlush(entity);
    }

    @Test
    void unknownMembershipIdFallsBackToANewEntity() {
        when(memberships.findById(55L)).thenReturn(Optional.empty());
        when(memberships.saveAndFlush(any(DirectoryMembershipEntity.class))).thenAnswer(i -> i.getArgument(0));
        ObservedMembership membership = new ObservedMembership();
        membership.setId(55L);
        membership.setMember("CN=Zoe,OU=Users");

        assertEquals("CN=Zoe,OU=Users", provider.save(membership).getMember());
    }

    @Test
    void allMembershipsAreReadSortedByEntitlementThenMember() {
        when(memberships.findAll(Sort.by("entitlement", "member"))).thenReturn(List.of(membershipEntity()));

        List<ObservedMembership> all = provider.findAllMemberships();

        assertEquals(1, all.size());
        assertEquals("GG-Compta", all.get(0).getEntitlement());
    }
}
