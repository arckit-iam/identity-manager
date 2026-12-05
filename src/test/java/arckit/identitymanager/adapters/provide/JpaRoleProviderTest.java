// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import arckit.identitymanager.domain.model.EntitlementRef;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.model.Scope;

class JpaRoleProviderTest {

    private JpaRoleRepository repository;
    private JpaRoleProvider provider;

    @BeforeEach
    void setUp() {
        repository = mock(JpaRoleRepository.class);
        provider = new JpaRoleProvider(repository);
        when(repository.saveAndFlush(any(RoleEntity.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static RoleEntity entity(String name) {
        RoleEntity entity = new RoleEntity();
        entity.setId(4L);
        entity.setName(name);
        entity.setScope(Scope.TIER0);
        entity.getEntitlements().add(new RoleEntitlementEmbeddable("ad://DC01", "b-group"));
        entity.getEntitlements().add(new RoleEntitlementEmbeddable("ad://DC01", "a-group"));
        return entity;
    }

    @Test
    void savesANewRole() {
        Role role = new Role();
        role.setName("admin");
        role.setDescription("Administrateur");
        role.setScope(Scope.TIER0);
        role.setEntitlements(List.of(new EntitlementRef("ad://DC01", "arc-admins")));

        Role saved = provider.save(role);

        assertEquals("admin", saved.getName());
        assertEquals(Scope.TIER0, saved.getScope());
        assertEquals(List.of(new EntitlementRef("ad://DC01", "arc-admins")), saved.getEntitlements());
        assertNotNull(saved.getCreatedAt());
    }

    @Test
    void savingAnExistingRoleReplacesItsEntitlements() {
        RoleEntity existing = entity("admin");
        when(repository.findById(4L)).thenReturn(Optional.of(existing));
        Role role = new Role();
        role.setId(4L);
        role.setName("admin");
        role.setScope(Scope.TIER1);
        role.setEntitlements(List.of(new EntitlementRef("ldap://ldap1", "ops")));

        Role saved = provider.save(role);

        assertEquals(Scope.TIER1, saved.getScope());
        assertEquals(List.of(new EntitlementRef("ldap://ldap1", "ops")), saved.getEntitlements());
        assertEquals(1, existing.getEntitlements().size());
    }

    @Test
    void returnsEntitlementsSorted() {
        when(repository.findByName("admin")).thenReturn(Optional.of(entity("admin")));

        Role role = provider.findByName("admin").orElseThrow();

        assertEquals("a-group", role.getEntitlements().get(0).name());
        assertEquals("b-group", role.getEntitlements().get(1).name());
    }

    @Test
    void findsAllSortedByName() {
        when(repository.findAll(any(Sort.class))).thenReturn(List.of(entity("admin"), entity("reader")));

        assertEquals(2, provider.findAll().size());
        verify(repository).findAll(Sort.by("name"));
    }

    @Test
    void deletesByNameOnlyWhenItExists() {
        RoleEntity existing = entity("admin");
        when(repository.findByName("admin")).thenReturn(Optional.of(existing));
        when(repository.findByName("absent")).thenReturn(Optional.empty());

        provider.deleteByName("admin");
        provider.deleteByName("absent");

        verify(repository).delete(existing);
    }

    @Test
    void existsByNameDelegates() {
        when(repository.existsByName("admin")).thenReturn(true);

        assertTrue(provider.existsByName("admin"));
    }
}
