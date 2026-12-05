// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.util.regex.Pattern;

/**
 * Annuaire cible : un système dans lequel ARC crée des comptes et des appartenances (Active Directory, OpenLDAP, SCIM…).
 * L'identifiant est celui que les agents reconnaissent ({@code TARGET_SYSTEM}) : {@code <schéma>://<nom>}, par exemple
 * {@code ad://AD01} ou {@code ldap://LDAP01}.
 */
public record Directory(String id, String label, DirectoryType type) {

    private static final Pattern ID = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*://[^\\s/]+");

    public Directory {
        if (id == null || !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("A directory id has the form <scheme>://<name>, got: " + id);
        }
        label = label == null || label.isBlank() ? id : label.trim();
        type = type == null ? DirectoryType.fromId(id) : type;
    }
}
