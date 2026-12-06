// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.service;

import arckit.identitymanager.domain.model.EntitlementObservation;
import arckit.identitymanager.domain.model.MembershipObservation;

/**
 * Tient à jour l'état de l'annuaire tel que les agents le décrivent sur {@code arc.sync.entitlement} et
 * {@code arc.sync.assignment}. Un événement plus ancien que le dernier connu, ou déjà vu, est ignoré.
 */
public interface DirectoryObserver {

    void observe(EntitlementObservation observation);

    void observe(MembershipObservation observation);
}
