// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import arckit.personmanager.domain.exception.NotFoundException;
import arckit.personmanager.domain.model.Identity;
import arckit.personmanager.domain.port.EmployeeIdGenerator;
import arckit.personmanager.domain.port.IdentityProvider;
import arckit.personmanager.domain.service.IdentityManager;
import arckit.personmanager.domain.service.RightsManager;

@Service
public class HexaIdentityService implements IdentityManager {

    private final IdentityProvider identityProvider;
    private final EmployeeIdGenerator employeeIdGenerator;
    private final RightsManager rightsManager;

    @Autowired
    HexaIdentityService(IdentityProvider identityProvider, EmployeeIdGenerator employeeIdGenerator,
            RightsManager rightsManager) {
        this.identityProvider = identityProvider;
        this.employeeIdGenerator = employeeIdGenerator;
        this.rightsManager = rightsManager;
    }

    @Override
    public List<Identity> getIdentities() {
        return identityProvider.findAll();
    }

    @Override
    public Identity getIdentity(String employeeId) {
        return identityProvider.findByEmployeeId(employeeId)
                .orElseThrow(() -> new NotFoundException("The identity does not exist: " + employeeId));
    }

    @Override
    public Identity createIdentity(Identity identity) {
        String employeeId;
        do {
            employeeId = employeeIdGenerator.next();
        } while (identityProvider.existsByEmployeeId(employeeId));
        identity.setEmployeeId(employeeId);
        identity.setCreatedAt(OffsetDateTime.now());
        return identityProvider.save(identity);
    }

    @Override
    public Identity updateIdentity(String employeeId, Identity identity) {
        Identity existing = getIdentity(employeeId);
        existing.setFirstName(identity.getFirstName());
        existing.setLastName(identity.getLastName());
        existing.setEmail(identity.getEmail());
        existing.setTemporaryEmail(identity.getTemporaryEmail());
        return identityProvider.save(existing);
    }

    @Override
    public void deleteIdentity(String employeeId) {
        getIdentity(employeeId);
        rightsManager.releaseAll(employeeId);
        identityProvider.deleteByEmployeeId(employeeId);
    }
}
