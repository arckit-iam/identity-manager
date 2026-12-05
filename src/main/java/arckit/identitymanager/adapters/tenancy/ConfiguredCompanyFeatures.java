// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.tenancy;

import java.util.Set;

import arckit.identitymanager.domain.port.CompanyFeatures;

/**
 * Fonctions décidées par la configuration du déploiement, sans registre : toutes sont actives, sauf celles
 * listées dans {@code arc.features.disabled}. Identique pour toutes les entreprises.
 */
public class ConfiguredCompanyFeatures implements CompanyFeatures {

    private final Set<String> disabled;

    public ConfiguredCompanyFeatures(Set<String> disabled) {
        this.disabled = Set.copyOf(disabled);
    }

    @Override
    public boolean isEnabled(String company, String feature) {
        return !disabled.contains(feature);
    }
}
