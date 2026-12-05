// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.exception.NotFoundException;
import arckit.identitymanager.domain.exception.RoleConflictException;
import arckit.identitymanager.domain.model.Activity;
import arckit.identitymanager.domain.model.ActivityLine;
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.port.ActivityProvider;
import arckit.identitymanager.domain.port.AssignmentProvider;
import arckit.identitymanager.domain.service.ActivityManager;
import arckit.identitymanager.domain.service.RightsManager;

@Service
public class HexaActivityService implements ActivityManager {

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9._-]{0,99}");
    private static final int MAX_DESCRIPTION = 500;

    private final ActivityProvider activityProvider;
    private final AssignmentProvider assignmentProvider;
    private final RoleDeliveryValidator validator;
    private final RightsManager rightsManager;

    @Autowired
    HexaActivityService(ActivityProvider activityProvider, AssignmentProvider assignmentProvider,
            RoleDeliveryValidator validator, RightsManager rightsManager) {
        this.activityProvider = activityProvider;
        this.assignmentProvider = assignmentProvider;
        this.validator = validator;
        this.rightsManager = rightsManager;
    }

    @Override
    public List<Activity> getActivities() {
        return activityProvider.findAll();
    }

    @Override
    public Activity getActivity(String name) {
        return activityProvider.findByName(name)
                .orElseThrow(() -> new NotFoundException("The activity does not exist: " + name));
    }

    @Override
    public Activity createActivity(String name, String description, List<ActivityLine> lines) {
        String activityName = name == null ? "" : name.trim();
        if (!NAME.matcher(activityName).matches()) {
            throw new InvalidAccountException(
                    "Invalid activity name: lowercase letters, digits, '.', '_' or '-', 100 characters at most");
        }
        if (activityProvider.existsByName(activityName)) {
            throw new RoleConflictException("An activity with this name already exists: " + activityName);
        }
        Activity activity = new Activity();
        activity.setName(activityName);
        activity.setCreatedAt(OffsetDateTime.now());
        return activityProvider.save(fill(activity, description, lines));
    }

    @Override
    public Activity updateActivity(String name, String description, List<ActivityLine> lines) {
        Activity saved = activityProvider.save(fill(getActivity(name), description, lines));
        assignmentProvider.findByActivity(name).stream().map(Assignment::getEmployeeId).distinct()
                .forEach(rightsManager::reconcile);
        return saved;
    }

    @Override
    public void deleteActivity(String name) {
        getActivity(name);
        if (assignmentProvider.existsByActivity(name)) {
            throw new RoleConflictException("The activity is assigned to identities: " + name);
        }
        activityProvider.deleteByName(name);
    }

    private Activity fill(Activity activity, String description, List<ActivityLine> lines) {
        String text = description == null || description.isBlank() ? null : description.trim();
        if (text != null && text.length() > MAX_DESCRIPTION) {
            throw new InvalidAccountException(
                    "The activity description is limited to " + MAX_DESCRIPTION + " characters");
        }
        activity.setDescription(text);
        activity.setLines(clean(lines));
        return activity;
    }

    private List<ActivityLine> clean(List<ActivityLine> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new InvalidAccountException("An activity needs at least one role line");
        }
        Set<ActivityLine> seen = new HashSet<>();
        List<ActivityLine> cleaned = new ArrayList<>();
        for (ActivityLine line : lines) {
            if (line == null || isBlank(line.role())) {
                throw new InvalidAccountException("Each line needs a role");
            }
            String roleName = line.role().trim();
            ActivityLine trimmed = new ActivityLine(roleName, validator.accountTypeFor(roleName, line.accountType()));
            validator.validate(trimmed.role(), trimmed.accountType());
            if (!seen.add(trimmed)) {
                throw new InvalidAccountException(
                        "Duplicate line: " + trimmed.role() + " on " + trimmed.accountType());
            }
            cleaned.add(trimmed);
        }
        return cleaned;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
