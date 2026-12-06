// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import arckit.personmanager.adapters.tenancy.RequiresFeature;
import arckit.personmanager.domain.model.Caller;
import arckit.personmanager.domain.model.CallerProfile;
import arckit.personmanager.domain.model.Drift;
import arckit.personmanager.domain.service.DriftManager;
import arckit.personmanager.domain.service.RequestManager;

@RequiresFeature("roles-activities")
@RestController
public class RestDriftController {

    private final DriftManager driftManager;
    private final RequestManager requestManager;

    @Autowired
    public RestDriftController(DriftManager driftManager, RequestManager requestManager) {
        this.driftManager = driftManager;
        this.requestManager = requestManager;
    }

    /** Écarts entre l'annuaire et ARC, du plus récent au plus ancien ; vide tant que la découverte est désactivée. */
    @GetMapping("/drifts")
    public List<DriftDto> getDrifts() {
        return driftManager.getDrifts().stream().map(this::toDto).toList();
    }

    /** Écarts des personnes que l'appelant dirige (responsable d'équipe) ; tout appelant authentifié. */
    @GetMapping("/me/drifts")
    public List<DriftDto> getMyDrifts(Authentication authentication) {
        CallerProfile profile = requestManager.profile(Callers.of(authentication));
        return driftManager.getDrifts().stream()
                .filter(d -> d.employeeId() != null && profile.managedPeople().contains(d.employeeId()))
                .map(this::toDto).toList();
    }

    /** Écarts acceptés en exception, avec leur motif. */
    @GetMapping("/drifts/exceptions")
    public List<DriftExceptionDto> getExceptions() {
        return driftManager.getExceptions().stream().map(DriftExceptionDto::of).toList();
    }

    /** Retire le membre du groupe (ordre de retrait) : gestionnaire, administrateur ou responsable de la personne. */
    @PostMapping("/drifts/removal")
    public ResponseEntity<Void> remove(@RequestBody DriftActionRequest request, Authentication authentication) {
        driftManager.removeMembership(Callers.of(authentication), request.system(), request.entitlement(),
                request.member());
        return ResponseEntity.accepted().build();
    }

    /** Accepte l'écart en exception, avec un motif : gestionnaire ou administrateur. */
    @PostMapping("/drifts/exception")
    public DriftExceptionDto accept(@RequestBody DriftActionRequest request, Authentication authentication) {
        Caller caller = Callers.of(authentication);
        return DriftExceptionDto.of(driftManager.acceptException(caller, request.system(), request.entitlement(),
                request.member(), request.reason()));
    }

    /** Lève une exception : l'écart est de nouveau signalé s'il subsiste. */
    @DeleteMapping("/drifts/exception")
    public ResponseEntity<Void> revoke(@RequestParam String system, @RequestParam String entitlement,
            @RequestParam String member, Authentication authentication) {
        driftManager.revokeException(Callers.of(authentication), system, entitlement, member);
        return ResponseEntity.noContent().build();
    }

    private DriftDto toDto(Drift drift) {
        Long requestId = drift.member() == null ? null
                : requestManager.findPendingForDrift(drift.system(), drift.entitlement(), drift.member())
                        .map(r -> r.getId()).orElse(null);
        return DriftDto.of(drift, requestId);
    }
}
