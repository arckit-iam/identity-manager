// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import arckit.identitymanager.domain.exception.AccountConflictException;
import arckit.identitymanager.domain.exception.IdentityConflictException;
import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.RoleConflictException;
import arckit.identitymanager.domain.exception.TeamConflictException;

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
            TeamConflictException.class })
    public ResponseEntity<String> handleConflict(RuntimeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }
}
