// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

/** Annuaire cible du catalogue ; {@code primary} : l'annuaire qui reçoit les comptes dont le type n'en désigne aucun. */
public record DirectoryDto(String id, String label, String type, boolean primary) {
}
