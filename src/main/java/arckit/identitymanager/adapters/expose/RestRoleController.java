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
import arckit.identitymanager.domain.service.RoleManager;

@RequiresFeature("roles-activities")
@RestController
public class RestRoleController {

    private final RoleManager roleManager;
    private final DtoMapper mapper;

    @Autowired
    public RestRoleController(RoleManager roleManager, DtoMapper mapper) {
        this.roleManager = roleManager;
        this.mapper = mapper;
    }

    @GetMapping("/roles")
    public List<RoleDto> getRoles() {
        return roleManager.getRoles().stream().map(mapper::toDto).toList();
    }

    @GetMapping("/roles/{name}")
    public RoleDto getRole(@PathVariable String name) {
        return mapper.toDto(roleManager.getRole(name));
    }

    @PostMapping("/roles")
    public ResponseEntity<RoleDto> createRole(@RequestBody RoleRequest request) {
        RoleDto created = mapper.toDto(roleManager.createRole(request.name(), request.description(),
                request.scope(), mapper.toEntitlements(request.entitlements()), request.accountType(),
                mapper.toLifecycle(request.lifecycle())));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/roles/{name}")
    public RoleDto updateRole(@PathVariable String name, @RequestBody RoleRequest request) {
        if (request.name() != null && !request.name().equals(name)) {
            throw new InvalidAccountException("A role cannot be renamed");
        }
        return mapper.toDto(roleManager.updateRole(name, request.description(), request.scope(),
                mapper.toEntitlements(request.entitlements()), request.accountType(),
                mapper.toLifecycle(request.lifecycle())));
    }

    @DeleteMapping("/roles/{name}")
    public ResponseEntity<Void> deleteRole(@PathVariable String name) {
        roleManager.deleteRole(name);
        return ResponseEntity.noContent().build();
    }
}
