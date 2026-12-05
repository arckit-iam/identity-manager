// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Data;

/** Activité : fonction métier qui regroupe des rôles, chacun sur le type de compte qui le reçoit. */
@Data
public class Activity {

    Long id;
    String name;
    String description;
    List<ActivityLine> lines = new ArrayList<>();
    OffsetDateTime createdAt;
}
