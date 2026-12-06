// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.OffsetDateTime;

import lombok.Data;

/** Identité humaine, identifiée par son matricule ({@code employeeId}). */
@Data
public class Identity {
    Long id;
    String employeeId;
    String firstName;
    String lastName;
    /** Adresse d'entreprise : celle où sont envoyés les identifiants des comptes, dès qu'elle est renseignée. */
    String email;
    /**
     * Adresse provisoire (personnelle, ou de l'entreprise cliente) utilisée tant que l'entreprise n'a pas créé la
     * messagerie de la personne ; elle n'a plus d'objet une fois {@code email} renseigné.
     */
    String temporaryEmail;
    OffsetDateTime createdAt;
}
