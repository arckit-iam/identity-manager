// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import arckit.identitymanager.domain.model.AccountLifecycle;
import arckit.identitymanager.domain.model.EntitlementRef;
import arckit.identitymanager.domain.model.Role;
import arckit.identitymanager.domain.port.RoleProvider;

@Repository
public class JpaRoleProvider implements RoleProvider {

    private final JpaRoleRepository roleRepository;

    @Autowired
    public JpaRoleProvider(JpaRoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public Role save(Role role) {
        RoleEntity entity = role.getId() == null ? new RoleEntity()
                : roleRepository.findById(role.getId()).orElseGet(RoleEntity::new);
        entity.setName(role.getName());
        entity.setDescription(role.getDescription());
        entity.setScope(role.getScope());
        entity.setAccountType(role.getAccountType());
        AccountLifecycle lifecycle = role.getLifecycle() == null ? AccountLifecycle.DEFAULT : role.getLifecycle();
        entity.setCreateLeadDays(lifecycle.createLeadDays());
        entity.setEnableLeadDays(lifecycle.enableLeadDays());
        entity.setDisableDelayDays(lifecycle.disableDelayDays());
        entity.setDeleteDelayDays(lifecycle.deleteDelayDays());
        entity.getEntitlements().clear();
        role.getEntitlements()
                .forEach(e -> entity.getEntitlements().add(new RoleEntitlementEmbeddable(e.system(), e.name())));
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(role.getCreatedAt() != null ? role.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(roleRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Role> findByName(String name) {
        return roleRepository.findByName(name).map(this::toDomain);
    }

    @Override
    public boolean existsByName(String name) {
        return roleRepository.existsByName(name);
    }

    @Override
    public List<Role> findAll() {
        return roleRepository.findAll(Sort.by("name")).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteByName(String name) {
        roleRepository.findByName(name).ifPresent(roleRepository::delete);
    }

    private Role toDomain(RoleEntity entity) {
        Role role = new Role();
        role.setId(entity.getId());
        role.setName(entity.getName());
        role.setDescription(entity.getDescription());
        role.setScope(entity.getScope());
        role.setAccountType(entity.getAccountType());
        role.setLifecycle(new AccountLifecycle(entity.getCreateLeadDays(), entity.getEnableLeadDays(),
                entity.getDisableDelayDays(), entity.getDeleteDelayDays()));
        List<EntitlementRef> entitlements = new ArrayList<>(entity.getEntitlements().stream()
                .map(e -> new EntitlementRef(e.getSystem(), e.getName())).toList());
        entitlements.sort(Comparator.comparing(EntitlementRef::system).thenComparing(EntitlementRef::name));
        role.setEntitlements(entitlements);
        role.setCreatedAt(entity.getCreatedAt());
        return role;
    }
}
