// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.model.RightRequest;

/** Persistance des demandes de droit. */
public interface RightRequestProvider {

    RightRequest save(RightRequest request);

    Optional<RightRequest> findById(Long id);

    /** Les demandes, de la plus récente à la plus ancienne ; {@code status} {@code null} : tous les états. */
    List<RightRequest> findAll(RequestStatus status);

    /** Demande en attente qui régularise cet écart (comparaison sans tenir compte de la casse), s'il y en a une. */
    Optional<RightRequest> findPendingByDrift(String system, String entitlement, String member);
}
