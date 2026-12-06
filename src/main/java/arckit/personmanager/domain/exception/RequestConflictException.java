// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.exception;

/** L'opération est incompatible avec l'état de la demande ou de l'écart (déjà décidée, déjà en cours…). */
public class RequestConflictException extends RuntimeException {
    public RequestConflictException(String message) {
        super(message);
    }
}
