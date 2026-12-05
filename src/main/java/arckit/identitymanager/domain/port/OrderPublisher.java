// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.UUID;

import arckit.identitymanager.domain.model.AccountOrder;
import arckit.identitymanager.domain.model.AssignmentOrder;

/** Transmet à arc-publisher les ordres de provisioning des comptes, ou leur annulation. */
public interface OrderPublisher {

    /** Soumet l'ordre ; il sera exécuté à {@code order.executeAt()}. Idempotent sur {@code order.id()}. */
    void submit(AccountOrder order);

    /** Soumet un ordre d'appartenance à un groupe ; mêmes garanties que ci-dessus (exécution à {@code executeAt}, idempotent). */
    void submit(AssignmentOrder order);

    /**
     * Annule un ordre pas encore exécuté. Sans effet si l'ordre est inconnu, déjà annulé ou déjà
     * pris en charge par l'exécution.
     */
    void cancel(UUID orderId);
}
