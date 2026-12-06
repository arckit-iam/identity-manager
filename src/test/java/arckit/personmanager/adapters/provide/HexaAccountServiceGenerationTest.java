// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import arckit.personmanager.adapters.config.ConfiguredDirectoryCatalog;
import arckit.personmanager.adapters.config.DirectoryProperties;
import arckit.personmanager.domain.exception.AccountConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.AccountKind;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.port.AccountProvider;
import arckit.personmanager.domain.port.AccountTypeCatalog;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.port.OrderPublisher;
import arckit.personmanager.domain.port.TeamProvider;
import arckit.personmanager.domain.service.OrderSchedule;

/** Comptes standard (I+6 chiffres) et admin (A+6 chiffres) dont l'identifiant est généré à partir du matricule. */
class HexaAccountServiceGenerationTest {

    private final AccountType standard = new AccountType("standard", AccountKind.USER,
            Pattern.compile("(?<identity>I\\d{6})"), List.of(), null, "{identity}");
    private final AccountType admin = new AccountType("admin", AccountKind.USER,
            Pattern.compile("A(?<number>\\d{6})"), List.of(), "I{number}", "A{number}");
    private final AccountType manual = new AccountType("manual", AccountKind.USER,
            Pattern.compile("(?<identity>[a-z]+)"), List.of());
    private final AccountType technical = new AccountType("service", AccountKind.NON_USER,
            Pattern.compile("svc-[a-z]+"), List.of(), null, "svc-x");

    private AccountProvider accounts;
    private IdentityProvider identities;
    private HexaAccountService service;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountProvider.class);
        identities = mock(IdentityProvider.class);
        OrderPublisher publisher = mock(OrderPublisher.class);
        List<AccountType> types = List.of(standard, admin, manual, technical);
        service = new HexaAccountService(accounts, identities, new AccountTypeCatalog() {
            @Override
            public List<AccountType> findAll() {
                return types;
            }

            @Override
            public Optional<AccountType> findByName(String name) {
                return types.stream().filter(t -> t.name().equals(name)).findFirst();
            }
        }, new ConfiguredDirectoryCatalog(new DirectoryProperties(), "ldap://LDAP01"), publisher,
                new OrderSchedule(Clock.systemUTC(), ZoneOffset.UTC),
                new CredentialRouting(identities, mock(TeamProvider.class)));
        when(accounts.save(any(Account.class))).thenAnswer(i -> i.getArgument(0));
        when(identities.existsByEmployeeId("I000042")).thenReturn(true);
    }

    @Test
    void generatesTheStandardAccountIdentifierFromTheEmployeeId() {
        Account created = service.createAccount(null, "standard", "I000042", Map.of());

        assertEquals("I000042", created.getIdentifier());
        assertEquals("standard", created.getType());
        assertEquals("I000042", created.getIdentity());
    }

    @Test
    void generatesTheAdminAccountIdentifierWithTheSameNumber() {
        Account created = service.createAccount(" ", "admin", "I000042", Map.of());

        assertEquals("A000042", created.getIdentifier());
        assertEquals("I000042", created.getIdentity());
    }

    @Test
    void anExistingGeneratedIdentifierIsAConflict() {
        when(accounts.existsByIdentifier("A000042")).thenReturn(true);

        assertThrows(AccountConflictException.class, () -> service.createAccount(null, "admin", "I000042", Map.of()));
    }

    @Test
    void generationNeedsATypeAnIdentityAndATypeThatCanGenerate() {
        assertThrows(InvalidAccountException.class, () -> service.createAccount(null, null, "I000042", Map.of()));
        assertThrows(InvalidAccountException.class, () -> service.createAccount(null, "admin", null, Map.of()));
        assertThrows(InvalidAccountException.class, () -> service.createAccount(null, "unknown", "I000042", Map.of()));
        assertThrows(InvalidAccountException.class, () -> service.createAccount(null, "service", "I000042", Map.of()));
        assertThrows(InvalidAccountException.class, () -> service.createAccount(null, "manual", "I000042", Map.of()));
        assertThrows(NotFoundException.class, () -> service.createAccount(null, "admin", "I999999", Map.of()));
    }

    @Test
    void anAdminAccountIsCorrelatedWithItsEmployeeIdWhenTyped() {
        Account created = service.createAccount("A000042", null, null, Map.of());

        assertEquals("admin", created.getType());
        assertEquals("I000042", created.getIdentity());
    }
}