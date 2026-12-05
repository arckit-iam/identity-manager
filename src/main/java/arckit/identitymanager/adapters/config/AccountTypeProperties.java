// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;
import arckit.identitymanager.domain.model.AccountKind;
import arckit.identitymanager.domain.model.MetadataType;

/**
 * Types de compte définis par le déploiement (HelmRelease, variables d'environnement) sous
 * {@code arc.accounts.types}. Exemple en variables d'environnement :
 * <pre>
 * ARC_ACCOUNTS_TYPES_0_NAME=service-account
 * ARC_ACCOUNTS_TYPES_0_KIND=USER
 * ARC_ACCOUNTS_TYPES_0_PATTERN=(?&lt;identity&gt;[a-z]+[0-9]+)
 * ARC_ACCOUNTS_TYPES_0_METADATA_0_NAME=owner
 * ARC_ACCOUNTS_TYPES_0_METADATA_0_TYPE=STRING
 * ARC_ACCOUNTS_TYPES_0_METADATA_0_REQUIRED=true
 * </pre>
 */
@Data
@ConfigurationProperties(prefix = "arc.accounts")
public class AccountTypeProperties {

    private List<Type> types = new ArrayList<>();

    @Data
    public static class Type {
        private String name;
        private AccountKind kind;
        private String pattern;
        /** Matricule de l'identité, construit à partir des groupes nommés ; par défaut, le groupe {@code identity}. */
        private String identityTemplate;
        /** Identifiant généré à partir du matricule ({identity}, {number}) ; vide : l'identifiant est saisi. */
        private String identifierTemplate;
        /** Annuaire cible des comptes de ce type (id du catalogue, ex. {@code ad://AD01}) ; vide : annuaire par défaut. */
        private String directory;
        private List<Field> metadata = new ArrayList<>();
    }

    @Data
    public static class Field {
        private String name;
        private MetadataType type = MetadataType.STRING;
        private boolean required;
    }
}
