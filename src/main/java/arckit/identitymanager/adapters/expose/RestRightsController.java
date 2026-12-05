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
import arckit.identitymanager.domain.model.Assignment;
import arckit.identitymanager.domain.service.RightsManager;

/** Assignations (activités ou rôles directs) portées par les contrats d'une identité, et droits effectifs qui en résultent. */
@RequiresFeature("roles-activities")
@RestController
public class RestRightsController {

    private final RightsManager rightsManager;
    private final DtoMapper mapper;

    @Autowired
    public RestRightsController(RightsManager rightsManager, DtoMapper mapper) {
        this.rightsManager = rightsManager;
        this.mapper = mapper;
    }

    @GetMapping("/identities/{employeeId}/assignments")
    public List<AssignmentDto> getAssignments(@PathVariable String employeeId) {
        return rightsManager.getAssignments(employeeId).stream().map(mapper::toDto).toList();
    }

    @GetMapping("/identities/{employeeId}/rights")
    public List<EffectiveRightDto> getRights(@PathVariable String employeeId) {
        return rightsManager.getRights(employeeId).stream().map(mapper::toDto).toList();
    }

    @PostMapping("/identities/{employeeId}/assignments")
    public ResponseEntity<AssignmentDto> assign(@PathVariable String employeeId,
            @RequestBody AssignmentRequest request) {
        boolean activity = request.activity() != null && !request.activity().isBlank();
        boolean role = request.role() != null && !request.role().isBlank();
        if (request.contractId() == null) {
            throw new InvalidAccountException("The contract is required");
        }
        if (activity == role) {
            throw new InvalidAccountException("Give either an activity, or a role with its account type");
        }
        Assignment assignment = activity
                ? rightsManager.assignActivity(employeeId, request.contractId(), request.activity(),
                        request.startDate(), request.endDate())
                : rightsManager.assignRole(employeeId, request.contractId(), request.role(), request.accountType(),
                        request.reason(), request.startDate(), request.endDate());
        return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toDto(assignment));
    }

    @PutMapping("/identities/{employeeId}/assignments/{assignmentId}")
    public AssignmentDto updateDates(@PathVariable String employeeId, @PathVariable Long assignmentId,
            @RequestBody DatesRequest request) {
        return mapper.toDto(rightsManager.updateAssignmentDates(employeeId, assignmentId, request.startDate(),
                request.endDate()));
    }

    @DeleteMapping("/identities/{employeeId}/assignments/{assignmentId}")
    public ResponseEntity<Void> remove(@PathVariable String employeeId, @PathVariable Long assignmentId) {
        rightsManager.removeAssignment(employeeId, assignmentId);
        return ResponseEntity.noContent().build();
    }
}
