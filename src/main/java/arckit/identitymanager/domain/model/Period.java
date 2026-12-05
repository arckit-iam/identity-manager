// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.domain.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Période de jours, bornes incluses. Une borne {@code null} est ouverte : sans début la période
 * remonte à l'infini, sans fin elle ne s'arrête jamais.
 */
public record Period(LocalDate start, LocalDate end) {

    public Period {
        if (start != null && end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("The end of a period cannot be before its start");
        }
    }

    /** Intersection de deux périodes, vide si elles ne se rencontrent pas. */
    public Optional<Period> intersect(Period other) {
        LocalDate from = latest(start, other.start);
        LocalDate to = earliest(end, other.end);
        if (from != null && to != null && to.isBefore(from)) {
            return Optional.empty();
        }
        return Optional.of(new Period(from, to));
    }

    /** Vrai si la période est entièrement passée à cette date (dernier jour révolu). */
    public boolean endedBefore(LocalDate day) {
        return end != null && end.isBefore(day);
    }

    /** Vrai si les deux périodes ont au moins un jour en commun. */
    public boolean overlaps(Period other) {
        return intersect(other).isPresent();
    }

    /**
     * Fusionne les périodes qui se chevauchent ou se suivent sans jour d'écart : deux contrats contigus
     * (le second commence le lendemain de la fin du premier) donnent une seule période. Chaque période doit avoir un début.
     */
    public static List<Period> merge(List<Period> periods) {
        List<Period> sorted = new ArrayList<>(periods);
        sorted.sort(Comparator.comparing(Period::start));
        List<Period> merged = new ArrayList<>();
        Period current = null;
        for (Period next : sorted) {
            if (current == null) {
                current = next;
            } else if (current.end() == null || !next.start().isAfter(current.end().plusDays(1))) {
                current = new Period(current.start(), latestEnd(current.end(), next.end()));
            } else {
                merged.add(current);
                current = next;
            }
        }
        if (current != null) {
            merged.add(current);
        }
        return merged;
    }

    private static LocalDate latest(LocalDate a, LocalDate b) {
        if (a == null) {
            return b;
        }
        return b == null || a.isAfter(b) ? a : b;
    }

    private static LocalDate earliest(LocalDate a, LocalDate b) {
        if (a == null) {
            return b;
        }
        return b == null || a.isBefore(b) ? a : b;
    }

    /** Fin la plus tardive, une fin ouverte l'emportant. */
    private static LocalDate latestEnd(LocalDate a, LocalDate b) {
        if (a == null || b == null) {
            return null;
        }
        return a.isAfter(b) ? a : b;
    }
}
