// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.exception;

/** La période du contrat chevauche celle d'un autre contrat du même type de la même personne. */
public class ContractConflictException extends RuntimeException {
    public ContractConflictException(String message) {
        super(message);
    }
}
