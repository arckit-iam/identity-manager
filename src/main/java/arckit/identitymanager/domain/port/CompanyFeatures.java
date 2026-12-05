// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

/**
 * Fonctions activées pour une entreprise (catalogue du document 18 d'arc-docs : {@code products},
 * {@code identities}, {@code accounts.user}, {@code roles-activities}, etc.).
 */
public interface CompanyFeatures {

    boolean isEnabled(String company, String feature);
}
