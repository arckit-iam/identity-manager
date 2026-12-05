// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.port.ActivityProvider;

@Repository
public class JpaActivityProvider implements ActivityProvider {

    private final JpaActivityRepository activityRepository;

    @Autowired
    public JpaActivityProvider(JpaActivityRepository activityRepository) {
        this.activityRepository = activityRepository;
    }

    @Override
    public Activity save(Activity activity) {
        ActivityEntity entity = activity.getId() == null ? new ActivityEntity()
                : activityRepository.findById(activity.getId()).orElseGet(ActivityEntity::new);
        entity.setName(activity.getName());
        entity.setDescription(activity.getDescription());
        entity.getLines().clear();
        activity.getLines().forEach(l -> entity.getLines().add(new ActivityLineEmbeddable(l.role(), l.accountType())));
        if (entity.getCreatedAt() == null) {
            entity.setCreatedAt(activity.getCreatedAt() != null ? activity.getCreatedAt() : OffsetDateTime.now());
        }
        return toDomain(activityRepository.saveAndFlush(entity));
    }

    @Override
    public Optional<Activity> findByName(String name) {
        return activityRepository.findByName(name).map(this::toDomain);
    }

    @Override
    public boolean existsByName(String name) {
        return activityRepository.existsByName(name);
    }

    @Override
    public List<Activity> findAll() {
        return activityRepository.findAll(Sort.by("name")).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByRole(String roleName) {
        return activityRepository.existsByLineRole(roleName);
    }

    @Override
    public void deleteByName(String name) {
        activityRepository.findByName(name).ifPresent(activityRepository::delete);
    }

    private Activity toDomain(ActivityEntity entity) {
        Activity activity = new Activity();
        activity.setId(entity.getId());
        activity.setName(entity.getName());
        activity.setDescription(entity.getDescription());
        List<ActivityLine> lines = new ArrayList<>(entity.getLines().stream()
                .map(l -> new ActivityLine(l.getRole(), l.getAccountType())).toList());
        lines.sort(Comparator.comparing(ActivityLine::role).thenComparing(ActivityLine::accountType));
        activity.setLines(lines);
        activity.setCreatedAt(entity.getCreatedAt());
        return activity;
    }
}
