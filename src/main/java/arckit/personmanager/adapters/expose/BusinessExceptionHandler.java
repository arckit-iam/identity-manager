// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import arckit.personmanager.domain.exception.AccountConflictException;
import arckit.personmanager.domain.exception.ContractConflictException;
import arckit.personmanager.domain.exception.IdentityConflictException;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.exception.NotAllowedException;
import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.exception.RequestConflictException;
import arckit.personmanager.domain.exception.RoleConflictException;
import arckit.personmanager.domain.exception.TeamConflictException;

@RestControllerAdvice
public class BusinessExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<String> handleNotFound(NotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    @ExceptionHandler(InvalidAccountException.class)
    public ResponseEntity<String> handleInvalidAccount(InvalidAccountException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ex.getMessage());
    }

    @ExceptionHandler({ AccountConflictException.class, IdentityConflictException.class, RoleConflictException.class,
            TeamConflictException.class, RequestConflictException.class, ContractConflictException.class })
    public ResponseEntity<String> handleConflict(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }

    @ExceptionHandler(NotAllowedException.class)
    public ResponseEntity<String> handleNotAllowed(NotAllowedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ex.getMessage());
    }
}
