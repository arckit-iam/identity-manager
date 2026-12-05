// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

/** Les fonctions de l'entreprise n'ont pu être déterminées (registre injoignable, sans valeur en cache). */
public class CompanyFeaturesUnavailableException extends RuntimeException {

    public CompanyFeaturesUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
