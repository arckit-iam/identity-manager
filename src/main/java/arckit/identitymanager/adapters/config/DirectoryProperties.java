// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;
import arckit.identitymanager.domain.model.DirectoryType;

/**
 * Annuaires cibles définis par le déploiement sous {@code arc.directories.targets}. L'annuaire désigné par
 * {@code arc.publisher.target-system} existe toujours et reste l'annuaire par défaut. Exemple :
 * <pre>
 * ARC_DIRECTORIES_TARGETS_0_ID=ad://AD01
 * ARC_DIRECTORIES_TARGETS_0_LABEL=Active Directory siège
 * ARC_DIRECTORIES_TARGETS_1_ID=ldap://LDAP01
 * ARC_DIRECTORIES_TARGETS_2_ID=scim://okta
 * </pre>
 */
@Data
@ConfigurationProperties(prefix = "arc.directories")
public class DirectoryProperties {

    private List<Target> targets = new ArrayList<>();

    @Data
    public static class Target {
        private String id;
        private String label;
        /** Facultatif : déduit du schéma de l'identifiant. */
        private DirectoryType type;
    }
}
