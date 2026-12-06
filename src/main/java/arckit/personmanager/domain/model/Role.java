// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/**
 * Rôle : ensemble cohérent de droits (groupes d'annuaire), éventuellement de plusieurs produits.
 * Le nom est l'identifiant du rôle et ne change pas ; le niveau (scope) est déclaré à la création.
 * Un rôle peut désigner le type de compte qu'il délivre (l'annuaire cible en découle) et la règle de cycle de vie de ce
 * compte : créer à l'avance, activer plus tard, désactiver puis supprimer après la fin des droits.
 */
@Data
public class Role {
    Long id;
    String name;
    String description;
    Scope scope;
    /** Type de compte utilisateur que le rôle délivre ; {@code null} : choisi à chaque assignation (rôles historiques). */
    String accountType;
    AccountLifecycle lifecycle = AccountLifecycle.DEFAULT;
    List<EntitlementRef> entitlements = new ArrayList<>();
    /**
     * Niveaux de validation d'une demande de ce rôle, dans l'ordre et sans doublon ; vide : accepté sans validation.
     */
    List<ValidationLevel> validationLevels = new ArrayList<>();
    OffsetDateTime createdAt;
}
