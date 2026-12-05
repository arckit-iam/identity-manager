// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Ligne de la table {@code activity_line} : un rôle délivré sur un type de compte. */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLineEmbeddable {

    @Column(name = "role_name")
    private String role;

    @Column(name = "account_type")
    private String accountType;
}
