// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import arckit.personmanager.adapters.tenancy.RequiresFeature;
import arckit.personmanager.domain.model.RequestStatus;
import arckit.personmanager.domain.exception.InvalidAccountException;
import arckit.personmanager.domain.service.RequestManager;

/**
 * Demandes de droit et validation. Tout appelant authentifié y accède : ce que chacun voit et décide dépend de son
 * rôle ARC et des équipes qu'il dirige, contrôlés par le service.
 */
@RequiresFeature("roles-activities")
@RestController
public class RestRequestController {

    private final RequestManager requestManager;
    private final DtoMapper mapper;

    @Autowired
    public RestRequestController(RequestManager requestManager, DtoMapper mapper) {
        this.requestManager = requestManager;
        this.mapper = mapper;
    }

    /** L'appelant pour ARC : matricule rapproché, équipes dirigées et personnes sous sa responsabilité. */
    @GetMapping("/me")
    public ProfileDto me(Authentication authentication) {
        return ProfileDto.of(requestManager.profile(Callers.of(authentication)));
    }

    /** Demandes visibles par l'appelant, de la plus récente à la plus ancienne ; {@code status} filtre l'état. */
    @GetMapping("/requestable")
    public List<RequestableDto> requestable() {
        return requestManager.requestables().stream().map(RequestableDto::of).toList();
    }

    @GetMapping("/requests")
    public List<RightRequestDto> getRequests(@RequestParam(required = false) String status,
            Authentication authentication) {
        return requestManager.getRequests(Callers.of(authentication), parse(status)).stream()
                .map(RightRequestDto::of).toList();
    }

    @GetMapping("/requests/contracts")
    public List<ContractDto> contracts(@RequestParam String employeeId, Authentication authentication) {
        return requestManager.contractsFor(Callers.of(authentication), employeeId).stream().map(mapper::toDto)
                .toList();
    }

    @GetMapping("/requests/{id}")
    public RightRequestDto getRequest(@PathVariable Long id, Authentication authentication) {
        return RightRequestDto.of(requestManager.getRequest(Callers.of(authentication), id));
    }

    @PostMapping("/requests")
    public ResponseEntity<RightRequestDto> create(@RequestBody RightRequestRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(RightRequestDto
                .of(requestManager.create(Callers.of(authentication), request.toCommand())));
    }

    @PostMapping("/requests/{id}/approval")
    public RightRequestDto approve(@PathVariable Long id, @RequestBody(required = false) DecisionRequest decision,
            Authentication authentication) {
        return RightRequestDto.of(requestManager.approve(Callers.of(authentication), id, comment(decision)));
    }

    @PostMapping("/requests/{id}/rejection")
    public RightRequestDto reject(@PathVariable Long id, @RequestBody(required = false) DecisionRequest decision,
            Authentication authentication) {
        return RightRequestDto.of(requestManager.reject(Callers.of(authentication), id, comment(decision)));
    }

    @PostMapping("/requests/{id}/cancellation")
    public RightRequestDto cancel(@PathVariable Long id, Authentication authentication) {
        return RightRequestDto.of(requestManager.cancel(Callers.of(authentication), id));
    }

    private static String comment(DecisionRequest decision) {
        return decision == null ? null : decision.comment();
    }

    private static RequestStatus parse(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return RequestStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidAccountException("Unknown status: " + status);
        }
    }
}
