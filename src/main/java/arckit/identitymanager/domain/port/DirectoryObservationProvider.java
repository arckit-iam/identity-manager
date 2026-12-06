// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;
import java.util.Optional;

import arckit.identitymanager.domain.model.ObservedEntitlement;
import arckit.identitymanager.domain.model.ObservedMembership;

/** Persistance de l'état observé de l'annuaire (groupes et appartenances). */
public interface DirectoryObservationProvider {

    Optional<ObservedEntitlement> findEntitlement(String system, String name);

    ObservedEntitlement save(ObservedEntitlement entitlement);

    List<ObservedEntitlement> findAllEntitlements();

    Optional<ObservedMembership> findMembership(String system, String member, String entitlement);

    ObservedMembership save(ObservedMembership membership);

    List<ObservedMembership> findAllMemberships();
}
