// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

/** Corps de création ou de modification d'une équipe ; le nom n'est lu qu'à la création. */
public record TeamRequest(String name, String description, String parent) {
}
