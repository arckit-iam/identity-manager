// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.Data;

/**
 * Droit effectif : un rôle sur un compte de l'identité, pendant une période. C'est l'union des périodes des assignations
 * qui le justifient ; il génère les ordres d'ajout aux groupes du rôle (à la date de début) et de retrait (le lendemain de la
 * date de fin).
 */
@Data
public class EffectiveRight {

    Long id;
    String employeeId;
    String role;
    String accountType;
    /** Compte de l'identité sur lequel le rôle est délivré. */
    String account;
    LocalDate startDate;
    /** Dernier jour (inclus) ; {@code null} : sans fin. */
    LocalDate endDate;
    /** Ordres d'ajout aux groupes du rôle (un par droit du rôle). */
    List<UUID> addOrderIds = new ArrayList<>();
    /** Ordres de retrait planifiés à la date de fin, tant qu'ils ne sont pas exécutés. */
    List<UUID> removeOrderIds = new ArrayList<>();
    OffsetDateTime createdAt;

    public Period period() {
        return new Period(startDate, endDate);
    }
}
