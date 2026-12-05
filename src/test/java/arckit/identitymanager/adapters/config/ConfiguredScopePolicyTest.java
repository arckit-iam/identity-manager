// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.model.Scope;

class ConfiguredScopePolicyTest {

    private static ConfiguredScopePolicy policy(Map<String, List<String>> scopes) {
        RightsProperties properties = new RightsProperties();
        properties.setScopes(scopes);
        return new ConfiguredScopePolicy(properties);
    }

    @Test
    void anUnconfiguredLevelIsNotRestricted() {
        ConfiguredScopePolicy policy = policy(Map.of());

        assertTrue(policy.allows(Scope.TIER0, "standard"));
        assertTrue(policy.allows(Scope.TIER2, "admin"));
    }

    @Test
    void aConfiguredLevelOnlyAllowsItsAccountTypes() {
        ConfiguredScopePolicy policy = policy(Map.of("tier0", List.of(" admin ", ""), "TIER2", List.of("standard")));

        assertTrue(policy.allows(Scope.TIER0, "admin"));
        assertFalse(policy.allows(Scope.TIER0, "standard"));
        assertTrue(policy.allows(Scope.TIER2, "standard"));
        assertFalse(policy.allows(Scope.TIER2, "admin"));
        assertTrue(policy.allows(Scope.TIER1, "admin"));
    }

    @Test
    void rejectsAnUnknownLevel() {
        assertThrows(InvalidAccountException.class, () -> policy(Map.of("tier9", List.of("admin"))));
    }
}
