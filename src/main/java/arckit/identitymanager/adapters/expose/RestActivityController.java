// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.expose;

import arckit.identitymanager.adapters.tenancy.RequiresFeature;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import arckit.identitymanager.domain.exception.InvalidAccountException;
import arckit.identitymanager.domain.service.ActivityManager;

@RequiresFeature("roles-activities")
@RestController
public class RestActivityController {

    private final ActivityManager activityManager;
    private final DtoMapper mapper;

    @Autowired
    public RestActivityController(ActivityManager activityManager, DtoMapper mapper) {
        this.activityManager = activityManager;
        this.mapper = mapper;
    }

    @GetMapping("/activities")
    public List<ActivityDto> getActivities() {
        return activityManager.getActivities().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/activities/{name}")
    public ActivityDto getActivity(@PathVariable String name) {
        return mapper.toDto(activityManager.getActivity(name));
    }

    @PostMapping("/activities")
    public ResponseEntity<ActivityDto> createActivity(@RequestBody ActivityRequest request) {
        ActivityDto created = mapper.toDto(activityManager.createActivity(request.name(), request.description(),
                mapper.toLines(request.lines())));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/activities/{name}")
    public ActivityDto updateActivity(@PathVariable String name, @RequestBody ActivityRequest request) {
        if (request.name() != null && !request.name().equals(name)) {
            throw new InvalidAccountException("An activity cannot be renamed");
        }
        return mapper.toDto(activityManager.updateActivity(name, request.description(),
                mapper.toLines(request.lines())));
    }

    @DeleteMapping("/activities/{name}")
    public ResponseEntity<Void> deleteActivity(@PathVariable String name) {
        activityManager.deleteActivity(name);
        return ResponseEntity.noContent().build();
    }
}
