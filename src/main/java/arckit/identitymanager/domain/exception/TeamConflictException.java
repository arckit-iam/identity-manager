// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.exception;

/** Une équipe portant ce nom existe déjà, ou l'équipe ne peut pas être supprimée dans son état actuel. */
public class TeamConflictException extends RuntimeException {
    public TeamConflictException(String message) {
        super(message);
    }
}
