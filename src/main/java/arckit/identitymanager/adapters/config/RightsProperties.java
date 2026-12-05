// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.config;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;

/** Droits : {@code arc.rights.scopes.<niveau>} liste les types de compte qui peuvent recevoir un rôle de ce niveau. */
@Data
@ConfigurationProperties(prefix = "arc.rights")
public class RightsProperties {

    private Map<String, List<String>> scopes = new HashMap<>();
}
