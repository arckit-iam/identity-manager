// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

/** Famille d'annuaire cible, déduite du schéma de son identifiant ({@code ad://}, {@code ldap://}, {@code scim://}). */
public enum DirectoryType {
    AD, LDAP, SCIM, OTHER;

    /** Famille correspondant au schéma de l'identifiant ; {@link #OTHER} pour un schéma inconnu. */
    public static DirectoryType fromId(String id) {
        if (id == null) {
            return OTHER;
        }
        int end = id.indexOf("://");
        String scheme = end < 0 ? id : id.substring(0, end);
        return switch (scheme.toLowerCase(java.util.Locale.ROOT)) {
            case "ad" -> AD;
            case "ldap", "ldaps" -> LDAP;
            case "scim" -> SCIM;
            default -> OTHER;
        };
    }
}
