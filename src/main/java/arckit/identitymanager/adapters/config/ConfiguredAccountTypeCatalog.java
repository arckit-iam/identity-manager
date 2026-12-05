// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import arckit.identitymanager.domain.model.AccountType;
import arckit.identitymanager.domain.model.MetadataField;
import arckit.identitymanager.domain.port.AccountTypeCatalog;
import arckit.identitymanager.domain.port.DirectoryCatalog;

/**
 * Catalogue construit au démarrage depuis la configuration : une regex invalide ou un type en double
 * empêche le démarrage plutôt que de fausser silencieusement la corrélation.
 */
@Component
@EnableConfigurationProperties(AccountTypeProperties.class)
public class ConfiguredAccountTypeCatalog implements AccountTypeCatalog {

    private final List<AccountType> types;

    public ConfiguredAccountTypeCatalog(AccountTypeProperties properties) {
        this(properties, null);
    }

    @Autowired
    public ConfiguredAccountTypeCatalog(AccountTypeProperties properties, DirectoryCatalog directories) {
        Set<String> names = new HashSet<>();
        this.types = properties.getTypes().stream().map(type -> {
            if (!names.add(type.getName())) {
                throw new IllegalArgumentException("Duplicate account type: " + type.getName());
            }
            AccountType domain = toDomain(type);
            if (directories != null && domain.directory() != null && directories.findById(domain.directory()).isEmpty()) {
                throw new IllegalArgumentException("Account type '" + type.getName() + "' targets the unknown directory '"
                        + domain.directory() + "'");
            }
            return domain;
        }).toList();
    }

    private static AccountType toDomain(AccountTypeProperties.Type type) {
        if (type.getPattern() == null || type.getPattern().isBlank()) {
            throw new IllegalArgumentException("Account type '" + type.getName() + "' needs a pattern");
        }
        Pattern pattern;
        try {
            pattern = Pattern.compile(type.getPattern());
        } catch (PatternSyntaxException e) {
            throw new IllegalArgumentException(
                    "Invalid pattern for account type '" + type.getName() + "': " + e.getDescription(), e);
        }
        List<MetadataField> fields = type.getMetadata().stream()
                .map(f -> new MetadataField(f.getName(), f.getType(), f.isRequired()))
                .toList();
        return new AccountType(type.getName(), type.getKind(), pattern, fields, type.getIdentityTemplate(),
                type.getIdentifierTemplate(), type.getDirectory());
    }

    @Override
    public List<AccountType> findAll() {
        return types;
    }

    @Override
    public Optional<AccountType> findByName(String name) {
        return types.stream().filter(t -> t.name().equals(name)).findFirst();
    }
}
