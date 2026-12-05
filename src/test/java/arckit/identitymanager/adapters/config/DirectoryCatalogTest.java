// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import arckit.identitymanager.domain.model.AccountKind;
import arckit.identitymanager.domain.model.Directory;
import arckit.identitymanager.domain.model.DirectoryType;
import arckit.identitymanager.domain.model.EntitlementRef;

class DirectoryCatalogTest {

    private static DirectoryProperties bind(Map<String, String> source) {
        return new Binder(new MapConfigurationPropertySource(source))
                .bind("arc.directories", DirectoryProperties.class).orElseGet(DirectoryProperties::new);
    }

    @Test
    void theDefaultTargetIsTheOnlyDirectoryWhenNoneIsDeclared() {
        ConfiguredDirectoryCatalog catalog = new ConfiguredDirectoryCatalog(new DirectoryProperties(),
                "ldap://LDAP01");

        assertEquals(1, catalog.findAll().size());
        assertEquals("ldap://LDAP01", catalog.defaultDirectory().id());
        assertEquals(DirectoryType.LDAP, catalog.defaultDirectory().type());
    }

    @Test
    void declaredDirectoriesComeAfterTheDefaultOne() {
        ConfiguredDirectoryCatalog catalog = new ConfiguredDirectoryCatalog(bind(Map.of(
                "arc.directories.targets[0].id", "ad://AD01",
                "arc.directories.targets[0].label", "Active Directory",
                "arc.directories.targets[1].id", "ldap://LDAP01",
                "arc.directories.targets[2].id", "scim://saas",
                "arc.directories.targets[2].label", "SaaS RH")), "ldap://LDAP01");

        assertEquals(java.util.List.of("ldap://LDAP01", "ad://AD01", "scim://saas"),
                catalog.findAll().stream().map(Directory::id).toList());
        assertEquals(DirectoryType.AD, catalog.findById("ad://AD01").orElseThrow().type());
        assertEquals("Active Directory", catalog.findById("ad://AD01").orElseThrow().label());
        assertEquals(DirectoryType.SCIM, catalog.findById("scim://saas").orElseThrow().type());
        assertTrue(catalog.findById("ldap://other").isEmpty());
    }

    @Test
    void rejectsDuplicatesAndMalformedIds() {
        assertThrows(IllegalArgumentException.class, () -> new ConfiguredDirectoryCatalog(bind(Map.of(
                "arc.directories.targets[0].id", "ad://AD01",
                "arc.directories.targets[1].id", "ad://AD01")), "ldap://LDAP01"));
        assertThrows(IllegalArgumentException.class, () -> new ConfiguredDirectoryCatalog(bind(Map.of(
                "arc.directories.targets[0].id", "AD01")), "ldap://LDAP01"));
    }

    @Test
    void typeIsDerivedFromTheScheme() {
        assertEquals(DirectoryType.AD, DirectoryType.fromId("ad://X"));
        assertEquals(DirectoryType.LDAP, DirectoryType.fromId("ldaps://X"));
        assertEquals(DirectoryType.SCIM, DirectoryType.fromId("SCIM://X"));
        assertEquals(DirectoryType.OTHER, DirectoryType.fromId("db://X"));
        assertEquals(DirectoryType.OTHER, DirectoryType.fromId(null));
    }

    @Test
    void accountTypeCanBeBoundToADirectory() {
        DirectoryProperties directories = bind(Map.of("arc.directories.targets[0].id", "ad://AD01"));
        ConfiguredDirectoryCatalog directoryCatalog = new ConfiguredDirectoryCatalog(directories, "ldap://LDAP01");
        AccountTypeProperties types = new Binder(new MapConfigurationPropertySource(Map.of(
                "arc.accounts.types[0].name", "ad-standard",
                "arc.accounts.types[0].kind", "USER",
                "arc.accounts.types[0].pattern", "(?<identity>I[0-9]{6})",
                "arc.accounts.types[0].directory", "ad://AD01",
                "arc.accounts.types[1].name", "plain",
                "arc.accounts.types[1].kind", "USER",
                "arc.accounts.types[1].pattern", "(?<identity>[a-z]+)")))
                .bind("arc.accounts", AccountTypeProperties.class).get();

        ConfiguredAccountTypeCatalog catalog = new ConfiguredAccountTypeCatalog(types, directoryCatalog);

        var bound = catalog.findByName("ad-standard").orElseThrow();
        assertEquals("ad://AD01", bound.directory());
        assertEquals(AccountKind.USER, bound.kind());
        assertTrue(bound.accepts(new EntitlementRef("ad://AD01", "g")));
        assertFalse(bound.accepts(new EntitlementRef("ldap://LDAP01", "g")));
        var free = catalog.findByName("plain").orElseThrow();
        assertEquals(null, free.directory());
        assertTrue(free.accepts(new EntitlementRef("ldap://LDAP01", "g")));
    }

    @Test
    void accountTypeWithAnUnknownDirectoryIsRejected() {
        ConfiguredDirectoryCatalog directoryCatalog = new ConfiguredDirectoryCatalog(new DirectoryProperties(),
                "ldap://LDAP01");
        AccountTypeProperties types = new Binder(new MapConfigurationPropertySource(Map.of(
                "arc.accounts.types[0].name", "ad-standard",
                "arc.accounts.types[0].kind", "USER",
                "arc.accounts.types[0].pattern", "(?<identity>I[0-9]{6})",
                "arc.accounts.types[0].directory", "ad://AD01")))
                .bind("arc.accounts", AccountTypeProperties.class).get();

        assertThrows(IllegalArgumentException.class, () -> new ConfiguredAccountTypeCatalog(types, directoryCatalog));
    }
}
