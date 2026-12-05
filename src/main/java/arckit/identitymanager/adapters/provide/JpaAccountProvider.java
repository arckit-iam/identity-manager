// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.model.Account;
import arckit.identitymanager.domain.model.AccountSource;
import arckit.identitymanager.domain.port.AccountProvider;

@Repository
public class JpaAccountProvider implements AccountProvider {

    private final JpaAccountRepository accountRepository;
    private final JpaIdentityRepository identityRepository;

    @Autowired
    public JpaAccountProvider(JpaAccountRepository accountRepository, JpaIdentityRepository identityRepository) {
        this.accountRepository = accountRepository;
        this.identityRepository = identityRepository;
    }

    @Override
    public Account save(Account account) {
        AccountEntity entity = accountRepository.findByIdentifier(account.getIdentifier())
                .orElseGet(AccountEntity::new);
        entity.setIdentifier(account.getIdentifier());
        entity.setType(account.getType());
        entity.setDirectory(account.getDirectory());
        entity.setIdentityId(resolveIdentityId(account.getIdentity()));
        entity.setSource(account.getSource().name());
        entity.setMetadata(account.getMetadata() == null ? new HashMap<>() : new HashMap<>(account.getMetadata()));
        entity.setStartDate(account.getStartDate());
        entity.setEndDate(account.getEndDate());
        entity.setEnableDate(account.getEnableDate());
        entity.setDisableDate(account.getDisableDate());
        entity.setOrderId(account.getOrderId());
        entity.setEndOrderId(account.getEndOrderId());
        entity.setEnableOrderId(account.getEnableOrderId());
        entity.setDisableOrderId(account.getDisableOrderId());
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(account.getCreatedAt() != null ? account.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(accountRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Account> findByIdentifier(String identifier) {
        return accountRepository.findByIdentifier(identifier).map(this::toDomain);
    }

    @Override
    public boolean existsByIdentifier(String identifier) {
        return accountRepository.existsByIdentifier(identifier);
    }

    @Override
    public List<Account> findAll(String employeeId, String typeName, boolean uncorrelatedOnly) {
        Specification<AccountEntity> spec = (root, query, cb) -> cb.conjunction();
        if (employeeId != null) {
            Optional<IdentityEntity> identity = identityRepository.findByEmployeeId(employeeId);
            if (identity.isEmpty()) {
                return List.of();
            }
            Long identityId = identity.get().getId();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("identityId"), identityId));
        }
        if (typeName != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("type"), typeName));
        }
        if (uncorrelatedOnly) {
            spec = spec.and((root, query, cb) -> cb.isNull(root.get("identityId")));
        }
        return accountRepository.findAll(spec, Sort.by("identifier")).stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public void deleteByIdentifier(String identifier) {
        accountRepository.deleteByIdentifier(identifier);
    }

    private Long resolveIdentityId(String employeeId) {
        if (employeeId == null) {
            return null;
        }
        return identityRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new NotFoundException("The identity does not exist: " + employeeId))
                .getId();
    }

    private Account toDomain(AccountEntity entity) {
        Account account = new Account();
        account.setId(entity.getId());
        account.setIdentifier(entity.getIdentifier());
        account.setType(entity.getType());
        account.setDirectory(entity.getDirectory());
        account.setIdentity(entity.getIdentityId() == null ? null
                : identityRepository.findById(entity.getIdentityId()).map(IdentityEntity::getEmployeeId).orElse(null));
        account.setSource(AccountSource.valueOf(entity.getSource()));
        account.setMetadata(entity.getMetadata() == null ? new HashMap<>() : new HashMap<>(entity.getMetadata()));
        account.setStartDate(entity.getStartDate());
        account.setEndDate(entity.getEndDate());
        account.setEnableDate(entity.getEnableDate());
        account.setDisableDate(entity.getDisableDate());
        account.setOrderId(entity.getOrderId());
        account.setEndOrderId(entity.getEndOrderId());
        account.setEnableOrderId(entity.getEnableOrderId());
        account.setDisableOrderId(entity.getDisableOrderId());
        account.setCreatedAt(entity.getCreatedAt());
        return account;
    }
}
