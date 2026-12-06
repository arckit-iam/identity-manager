// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.port;

import java.util.List;

import arckit.identitymanager.domain.model.EffectiveRight;

/** Persistance des droits effectifs d'une identité. */
public interface EffectiveRightProvider {

    EffectiveRight save(EffectiveRight right);

    /** Droits d'une identité, triés par rôle, type de compte et début. */
    List<EffectiveRight> findByEmployee(String employeeId);

    /** Droits effectifs de toutes les identités de l'entreprise courante. */
    List<EffectiveRight> findAll();

    void deleteById(Long id);
}
