// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.AccountConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.AccountKind;
import arckit.personmanager.domain.model.AccountMatch;
import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.AccountSchedule;
import arckit.personmanager.domain.model.AccountSource;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.AccountTypeCatalog;
import arckit.personmanager.domain.port.DirectoryCatalog;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.OrderPublisher;
import arckit.personmanager.domain.service.AccountManager;
import arckit.personmanager.domain.service.OrderSchedule;

@Service
public class HexaAccountService implements AccountManager {

    private static final String DELETED = "DELETED";

    private final AccountProvider accountProvider;
    private final IdentityProvider identityProvider;
    private final AccountTypeCatalog catalog;
    private final DirectoryCatalog directories;
    private final OrderPublisher orderPublisher;
    private final OrderSchedule schedule;
    private final CredentialRouting credentialRouting;

    @Autowired
    HexaAccountService(AccountProvider accountProvider, IdentityProvider identityProvider,
            AccountTypeCatalog catalog, DirectoryCatalog directories, OrderPublisher orderPublisher,
            OrderSchedule schedule, CredentialRouting credentialRouting) {
        this.accountProvider = accountProvider;
        this.identityProvider = identityProvider;
        this.catalog = catalog;
        this.directories = directories;
        this.orderPublisher = orderPublisher;
        this.schedule = schedule;
        this.credentialRouting = credentialRouting;
    }

    @Override
    public List<AccountType> getAccountTypes() {
        return catalog.findAll().stream().filter(t -> t.kind() == AccountKind.USER).toList();
    }

    @Override
    public List<Account> getAccounts(String employeeId, String typeName, boolean uncorrelatedOnly) {
        return accountProvider.findAll(employeeId, typeName, uncorrelatedOnly);
    }

    @Override
    public Account getAccount(String identifier) {
        return accountProvider.findByIdentifier(identifier)
                .orElseThrow(() -> new NotFoundException("The account does not exist: " + identifier));
    }

    @Override
    public Account createAccount(String identifier, String typeName, String employeeId,
            Map<String, Object> metadata, AccountSchedule plan) {
        if (identifier == null || identifier.isBlank()) {
            identifier = generateIdentifier(typeName, employeeId);
        }
        if (accountProvider.existsByIdentifier(identifier)) {
            throw new AccountConflictException("The account already exists: " + identifier);
        }
        AccountMatch match = resolveType(identifier, typeName);
        String identity = employeeId != null ? employeeId : match.identity().orElse(null);
        if (identity == null) {
            throw new InvalidAccountException(
                    "An identity is required: none given and none captured by the type pattern");
        }
        if (!identityProvider.existsByEmployeeId(identity)) {
            throw new NotFoundException("The identity does not exist: " + identity);
        }
        match.type().validateMetadata(metadata);
        AccountSchedule dates = normalize(plan);
        validateDates(dates);

        Account account = new Account();
        account.setIdentifier(identifier);
        account.setType(match.type().name());
        account.setDirectory(match.type().directory() != null ? match.type().directory()
                : directories.defaultDirectory().id());
        account.setIdentity(identity);
        account.setSource(AccountSource.API);
        account.setMetadata(metadata == null ? new HashMap<>() : new HashMap<>(metadata));
        account.setStartDate(dates.startDate());
        account.setEnableDate(dates.enableDate());
        account.setDisableDate(dates.disableDate());
        account.setEndDate(dates.endDate());
        scheduleCreation(account);
        try {
            scheduleEnable(account);
            scheduleDisable(account);
            if (dates.endDate() != null) {
                scheduleEnd(account);
            }
        } catch (RuntimeException e) {
            cancel(account.getOrderId());
            cancel(account.getEnableOrderId());
            cancel(account.getDisableOrderId());
            cancel(account.getEndOrderId());
            throw e;
        }
        account.setCreatedAt(OffsetDateTime.now());
        return accountProvider.save(account);
    }

    /**
     * Ramène le calendrier à sa forme utile : une activation qui n'est pas postérieure à la création (ou à aujourd'hui)
     * n'est pas une étape, pas plus qu'une désactivation le jour de la suppression.
     */
    private AccountSchedule normalize(AccountSchedule plan) {
        return plan.normalized(schedule.today());
    }

    private void validateDates(AccountSchedule dates) {
        LocalDate start = dates.startDate();
        LocalDate end = dates.endDate();
        if (end != null && start != null && end.isBefore(start)) {
            throw new InvalidAccountException("The end date cannot be before the start date");
        }
        if (end != null && end.isBefore(schedule.today())) {
            throw new InvalidAccountException("The end date cannot be in the past");
        }
        if (dates.disableDate() != null && end != null && dates.disableDate().isAfter(end)) {
            throw new InvalidAccountException("The disable date cannot be after the end date");
        }
        if (dates.enableDate() != null && end != null && dates.enableDate().isAfter(end)) {
            throw new InvalidAccountException("The enable date cannot be after the end date");
        }
        if (dates.enableDate() != null && dates.disableDate() != null
                && dates.disableDate().isBefore(dates.enableDate())) {
            throw new InvalidAccountException("The disable date cannot be before the enable date");
        }
    }

    /** Vrai si le compte est désactivé à cet instant : activation pas encore atteinte, ou désactivation passée. */
    private boolean isDisabled(Account account) {
        return account.getEnableDate() != null && !schedule.hasStarted(account.getEnableDate())
                || account.getDisableDate() != null && schedule.hasEnded(account.getDisableDate());
    }

    private void scheduleCreation(Account account) {
        UUID id = UUID.randomUUID();
        orderPublisher.submit(AccountOrder.of(id, AccountOrder.Action.CREATE, account,
                schedule.startAt(account.getStartDate()), "account:" + account.getIdentifier(),
                !isDisabled(account), credentialRouting.forIdentity(account.getIdentity())));
        account.setOrderId(id);
    }

    private void scheduleEnable(Account account) {
        account.setEnableOrderId(null);
        if (account.getEnableDate() != null && !schedule.hasStarted(account.getEnableDate())) {
            UUID id = UUID.randomUUID();
            orderPublisher.submit(AccountOrder.of(id, AccountOrder.Action.ENABLE, account,
                    schedule.startAt(account.getEnableDate()), "account:" + account.getIdentifier() + ":enable"));
            account.setEnableOrderId(id);
        }
    }

    private void scheduleDisable(Account account) {
        account.setDisableOrderId(null);
        if (account.getDisableDate() != null && !schedule.hasEnded(account.getDisableDate())) {
            UUID id = UUID.randomUUID();
            orderPublisher.submit(AccountOrder.of(id, AccountOrder.Action.DISABLE, account,
                    schedule.endAt(account.getDisableDate()), "account:" + account.getIdentifier() + ":disable"));
            account.setDisableOrderId(id);
        }
    }

    private void scheduleEnd(Account account) {
        UUID id = UUID.randomUUID();
        orderPublisher.submit(AccountOrder.of(id, AccountOrder.Action.DELETE, account,
                schedule.endAt(account.getEndDate()), "account:" + account.getIdentifier() + ":end"));
        account.setEndOrderId(id);
    }

    /** Ordre d'état immédiat, pour rattraper un état que le nouveau calendrier change tout de suite. */
    private void switchNow(Account account, AccountOrder.Action action) {
        orderPublisher.submit(AccountOrder.of(UUID.randomUUID(), action, account, schedule.now(),
                "account:" + account.getIdentifier() + ":" + action.name().toLowerCase()));
    }

    private void cancel(UUID orderId) {
        if (orderId != null) {
            orderPublisher.cancel(orderId);
        }
    }

    private String generateIdentifier(String typeName, String employeeId) {
        if (typeName == null || employeeId == null) {
            throw new InvalidAccountException(
                    "The account identifier is required, unless a type and an identity are given to generate it");
        }
        AccountType type = catalog.findByName(typeName)
                .orElseThrow(() -> new InvalidAccountException("Unknown account type: " + typeName));
        if (type.kind() != AccountKind.USER) {
            throw new InvalidAccountException("Type " + typeName + " is not a user account type");
        }
        if (!identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The identity does not exist: " + employeeId);
        }
        return type.identifierFor(employeeId).orElseThrow(
                () -> new InvalidAccountException("Type " + typeName + " cannot generate an identifier"));
    }

    private AccountMatch resolveType(String identifier, String typeName) {
        if (typeName == null) {
            return catalog.classify(identifier, AccountKind.USER).orElseThrow(
                    () -> new InvalidAccountException("No account type recognizes the identifier " + identifier));
        }
        AccountType type = catalog.findByName(typeName)
                .orElseThrow(() -> new InvalidAccountException("Unknown account type: " + typeName));
        if (type.kind() != AccountKind.USER) {
            throw new InvalidAccountException("Type " + typeName + " is not a user account type");
        }
        return type.match(identifier).orElseThrow(
                () -> new InvalidAccountException("The identifier does not match the pattern of type " + typeName));
    }

    @Override
    public Account updateMetadata(String identifier, Map<String, Object> metadata) {
        Account account = getAccount(identifier);
        AccountType type = catalog.findByName(account.getType())
                .orElseThrow(() -> new InvalidAccountException("Unknown account type: " + account.getType()));
        type.validateMetadata(metadata);
        account.setMetadata(metadata == null ? new HashMap<>() : new HashMap<>(metadata));
        return accountProvider.save(account);
    }

    @Override
    public Account correlate(String identifier, String employeeId) {
        Account account = getAccount(identifier);
        if (employeeId == null || !identityProvider.existsByEmployeeId(employeeId)) {
            throw new NotFoundException("The identity does not exist: " + employeeId);
        }
        account.setIdentity(employeeId);
        return accountProvider.save(account);
    }

    @Override
    public int correlateAll() {
        int correlated = 0;
        for (Account account : accountProvider.findAll(null, null, true)) {
            Optional<String> identity = catalog.findByName(account.getType())
                    .flatMap(type -> type.match(account.getIdentifier()))
                    .flatMap(AccountMatch::identity)
                    .filter(identityProvider::existsByEmployeeId);
            if (identity.isPresent()) {
                account.setIdentity(identity.get());
                accountProvider.save(account);
                correlated++;
            }
        }
        return correlated;
    }

    @Override
    public Account updateSchedule(String identifier, AccountSchedule plan) {
        Account account = getAccount(identifier);
        if (schedule.hasEnded(account.getEndDate())) {
            throw new AccountConflictException("The account has already expired: " + identifier);
        }
        boolean started = schedule.hasStarted(account.getStartDate());
        if (started && !Objects.equals(plan.startDate(), account.getStartDate())) {
            throw new InvalidAccountException("The start date cannot change once the account is created");
        }
        AccountSchedule dates = normalize(plan);
        validateDates(dates);
        boolean wasDisabled = started && isDisabled(account);

        if (!started) {
            // Rien n'existe encore dans l'annuaire : la création, qui porte l'état initial, est replanifiée avec les étapes.
            cancel(account.getOrderId());
            cancel(account.getEnableOrderId());
            cancel(account.getDisableOrderId());
            account.setStartDate(dates.startDate());
            account.setEnableDate(dates.enableDate());
            account.setDisableDate(dates.disableDate());
            scheduleCreation(account);
            scheduleEnable(account);
            scheduleDisable(account);
        } else {
            if (!Objects.equals(dates.enableDate(), account.getEnableDate())) {
                if (account.getEnableDate() != null && !schedule.hasStarted(account.getEnableDate())) {
                    cancel(account.getEnableOrderId());
                }
                account.setEnableDate(dates.enableDate());
                scheduleEnable(account);
            }
            if (!Objects.equals(dates.disableDate(), account.getDisableDate())) {
                if (account.getDisableDate() != null && !schedule.hasEnded(account.getDisableDate())) {
                    cancel(account.getDisableOrderId());
                }
                account.setDisableDate(dates.disableDate());
                scheduleDisable(account);
            }
            boolean disabled = isDisabled(account);
            if (wasDisabled && !disabled) {
                switchNow(account, AccountOrder.Action.ENABLE);
            } else if (!wasDisabled && disabled) {
                switchNow(account, AccountOrder.Action.DISABLE);
            }
        }
        if (!Objects.equals(dates.endDate(), account.getEndDate())) {
            cancel(account.getEndOrderId());
            account.setEndOrderId(null);
            account.setEndDate(dates.endDate());
            if (dates.endDate() != null) {
                scheduleEnd(account);
            }
        }
        return accountProvider.save(account);
    }

    @Override
    public void cancelPending(String identifier) {
        Account account = getAccount(identifier);
        if (!schedule.hasStarted(account.getStartDate())) {
            cancel(account.getOrderId());
            cancel(account.getEnableOrderId());
            cancel(account.getDisableOrderId());
            cancel(account.getEndOrderId());
            accountProvider.deleteByIdentifier(identifier);
        } else if (account.getEndDate() != null && !schedule.hasEnded(account.getEndDate())) {
            cancel(account.getEndOrderId());
            account.setEndOrderId(null);
            account.setEndDate(null);
            if (account.getDisableDate() != null && !schedule.hasEnded(account.getDisableDate())) {
                cancel(account.getDisableOrderId());
                account.setDisableOrderId(null);
                account.setDisableDate(null);
            }
            accountProvider.save(account);
        } else {
            throw new AccountConflictException("No pending order for the account: " + identifier);
        }
    }

    @Override
    public void deleteAccount(String identifier) {
        Account account = getAccount(identifier);
        cancel(account.getEndOrderId());
        cancel(account.getEnableOrderId());
        cancel(account.getDisableOrderId());
        if (!schedule.hasStarted(account.getStartDate())) {
            // Création encore à venir : rien n'existe dans l'annuaire, il suffit de l'annuler.
            cancel(account.getOrderId());
        } else if (!schedule.hasEnded(account.getEndDate())) {
            orderPublisher.submit(AccountOrder.of(UUID.randomUUID(), AccountOrder.Action.DELETE, account,
                    schedule.now(), "account:" + identifier + ":delete"));
        }
        accountProvider.deleteByIdentifier(identifier);
    }

    @Override
    public void discover(String identifier, String eventType) {
        if (identifier == null || identifier.isBlank()) {
            return;
        }
        if (DELETED.equalsIgnoreCase(eventType)) {
            accountProvider.deleteByIdentifier(identifier);
            return;
        }
        if (accountProvider.existsByIdentifier(identifier)) {
            return;
        }
        catalog.classify(identifier, AccountKind.USER).ifPresent(match -> {
            Account account = new Account();
            account.setIdentifier(identifier);
            account.setType(match.type().name());
            account.setIdentity(match.identity().filter(identityProvider::existsByEmployeeId).orElse(null));
            account.setSource(AccountSource.DISCOVERED);
            account.setCreatedAt(OffsetDateTime.now());
            accountProvider.save(account);
        });
    }
}
