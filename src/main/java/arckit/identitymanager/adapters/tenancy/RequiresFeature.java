// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Réserve un contrôleur (ou une méthode) aux entreprises qui ont la fonction. Sinon : {@code 403} avec le code
 * {@code FEATURE_DISABLED}. Une annotation sur la méthode l'emporte sur celle du contrôleur.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ ElementType.TYPE, ElementType.METHOD })
public @interface RequiresFeature {

    String value();
}
