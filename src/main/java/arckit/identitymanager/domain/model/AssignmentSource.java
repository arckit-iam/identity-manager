// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

/** Origine d'une assignation. */
public enum AssignmentSource {
    /** Une activité, portée par un contrat. */
    ACTIVITY,
    /** Un rôle assigné directement : exception, avec un motif obligatoire. */
    DIRECT
}
