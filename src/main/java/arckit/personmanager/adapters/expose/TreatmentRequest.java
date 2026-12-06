// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import arckit.personmanager.domain.model.EntitlementTreatment;

/** Traitement d'un groupe orphelin : {@code PRODUCT} (avec {@code product}) ou {@code TRANSVERSAL}. */
public record TreatmentRequest(String system, String name, EntitlementTreatment treatment, String product) {
}
