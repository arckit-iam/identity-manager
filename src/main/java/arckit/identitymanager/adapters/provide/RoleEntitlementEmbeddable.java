// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Ligne de la table {@code role_entitlement} : un droit référencé par un rôle. */
@Embeddable
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoleEntitlementEmbeddable {

    @Column(name = "target_system")
    private String system;

    @Column(name = "entitlement_name")
    private String name;
}
