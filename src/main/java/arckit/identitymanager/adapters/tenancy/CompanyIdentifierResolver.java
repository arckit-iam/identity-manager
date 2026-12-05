// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import org.hibernate.context.spi.CurrentTenantIdentifierResolver;

/**
 * Indique à Hibernate l'entreprise de la session : chaque requête et chaque écriture sur une entité
 * {@code @TenantId} est filtrée ou renseignée avec cette valeur.
 */
public class CompanyIdentifierResolver implements CurrentTenantIdentifierResolver<String> {

    @Override
    public String resolveCurrentTenantIdentifier() {
        return CompanyContext.current();
    }

    @Override
    public boolean validateExistingCurrentSessions() {
        return true;
    }
}
