// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.exception;

/** L'appelant n'a pas le droit d'effectuer cette opération (hors de son périmètre ou de son niveau de validation). */
public class NotAllowedException extends RuntimeException {
    public NotAllowedException(String message) {
        super(message);
    }
}
