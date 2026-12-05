// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import arckit.identitymanager.domain.model.Scope;
import arckit.identitymanager.domain.port.ScopePolicy;

/** Cohérence niveau de rôle / type de compte, lue dans la configuration ; un niveau non configuré n'est pas restreint. */
@Component
@EnableConfigurationProperties(RightsProperties.class)
public class ConfiguredScopePolicy implements ScopePolicy {

    private final Map<Scope, List<String>> allowed = new EnumMap<>(Scope.class);

    public ConfiguredScopePolicy(RightsProperties properties) {
        properties.getScopes().forEach((tier, types) -> allowed.put(Scope.parse(tier.toUpperCase(Locale.ROOT)),
                types.stream().map(String::trim).filter(t -> !t.isEmpty()).toList()));
    }

    @Override
    public boolean allows(Scope scope, String accountType) {
        List<String> types = allowed.get(scope);
        return types == null || types.contains(accountType);
    }
}
