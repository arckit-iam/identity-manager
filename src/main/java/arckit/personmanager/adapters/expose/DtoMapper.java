// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.expose;

import java.util.List;

import org.springframework.stereotype.Component;

import arckit.personmanager.domain.model.Account;
import arckit.personmanager.domain.model.AccountLifecycle;
import arckit.personmanager.domain.model.AccountType;
import arckit.personmanager.domain.model.Activity;
import arckit.personmanager.domain.model.ActivityLine;
import arckit.personmanager.domain.model.Assignment;
import arckit.personmanager.domain.model.Contract;
import arckit.personmanager.domain.model.ContractType;
import arckit.personmanager.domain.model.EffectiveRight;
import arckit.personmanager.domain.model.EntitlementRef;
import arckit.personmanager.domain.model.Identity;
import arckit.personmanager.domain.model.Role;
import arckit.personmanager.domain.model.Team;
import arckit.personmanager.domain.model.ValidationLevel;

@Component
public class DtoMapper {

    public AccountDto toDto(Account account) {
        return new AccountDto(account.getIdentifier(), account.getType(), account.getDirectory(), account.getIdentity(),
                account.getSource() == null ? null : account.getSource().name(), account.getMetadata(),
                account.getStartDate(), account.getEndDate(), account.getEnableDate(), account.getDisableDate(),
                account.getOrderId(), account.getEndOrderId(), account.getEnableOrderId(), account.getDisableOrderId(),
                account.getCreatedAt());
    }

    public AccountTypeDto toDto(AccountType type) {
        return new AccountTypeDto(type.name(), type.kind().name(), type.pattern().pattern(),
                type.metadata().stream()
                        .map(f -> new AccountTypeDto.MetadataFieldDto(f.name(), f.type().name(), f.required()))
                        .toList(),
                type.identityTemplate(), type.identifierTemplate(), type.directory());
    }

    public ContractDto toDto(Contract contract) {
        return new ContractDto(contract.getId(), contract.getEmployeeId(), contract.getReference(),
                contract.getSource(), contract.getType(), contract.getStartDate(),
                contract.getEndDate(), contract.getMetadata(), contract.getCreatedAt());
    }

    public ContractTypeDto toDto(ContractType type) {
        return new ContractTypeDto(type.name(), type.metadata().stream()
                .map(f -> new AccountTypeDto.MetadataFieldDto(f.name(), f.type().name(), f.required()))
                .toList());
    }

    public RoleDto toDto(Role role) {
        return new RoleDto(role.getName(), role.getDescription(), role.getScope().name(),
                role.getEntitlements().stream().map(e -> new RoleDto.EntitlementDto(e.system(), e.name())).toList(),
                role.getCreatedAt(), role.getAccountType(),
                new RoleDto.LifecycleDto(role.getLifecycle().createLeadDays(), role.getLifecycle().enableLeadDays(),
                        role.getLifecycle().disableDelayDays(), role.getLifecycle().deleteDelayDays()),
                role.getValidationLevels().stream().map(ValidationLevel::name).toList());
    }

    /** Niveaux de validation saisis ; {@code null} reste {@code null} (valeur absente). */
    public List<ValidationLevel> toLevels(List<String> levels) {
        return levels == null ? null : levels.stream().map(ValidationLevel::parse).toList();
    }

    public AccountLifecycle toLifecycle(RoleDto.LifecycleDto lifecycle) {
        return lifecycle == null ? AccountLifecycle.DEFAULT : new AccountLifecycle(lifecycle.createLeadDays(),
                lifecycle.enableLeadDays(), lifecycle.disableDelayDays(), lifecycle.deleteDelayDays());
    }

    public TeamDto toDto(Team team) {
        return new TeamDto(team.getName(), team.getDescription(), team.getParent(), List.copyOf(team.getManagers()),
                List.copyOf(team.getMembers()), team.getCreatedAt());
    }

    public List<EntitlementRef> toEntitlements(List<RoleDto.EntitlementDto> entitlements) {
        return entitlements == null ? null
                : entitlements.stream().map(e -> e == null ? null : new EntitlementRef(e.system(), e.name())).toList();
    }

    public ActivityDto toDto(Activity activity) {
        return new ActivityDto(activity.getName(), activity.getDescription(),
                activity.getLines().stream().map(l -> new ActivityDto.LineDto(l.role(), l.accountType())).toList(),
                activity.getCreatedAt());
    }

    public List<ActivityLine> toLines(List<ActivityDto.LineDto> lines) {
        return lines == null ? null
                : lines.stream().map(l -> l == null ? null : new ActivityLine(l.role(), l.accountType())).toList();
    }

    public AssignmentDto toDto(Assignment assignment) {
        return new AssignmentDto(assignment.getId(), assignment.getEmployeeId(), assignment.getContractId(),
                assignment.getSource().name(), assignment.getActivity(), assignment.getRole(),
                assignment.getAccountType(), assignment.getReason(), assignment.getStartDate(),
                assignment.getEndDate(), assignment.getCreatedAt());
    }

    public EffectiveRightDto toDto(EffectiveRight right) {
        return new EffectiveRightDto(right.getId(), right.getEmployeeId(), right.getRole(), right.getAccountType(),
                right.getAccount(), right.getStartDate(), right.getEndDate(), right.getCreatedAt());
    }

    public IdentityDto toDto(Identity identity) {
        return new IdentityDto(identity.getEmployeeId(), identity.getFirstName(), identity.getLastName(),
                identity.getEmail(), identity.getTemporaryEmail(), identity.getCreatedAt());
    }

    public Identity toDomain(IdentityRequest request) {
        Identity identity = new Identity();
        identity.setFirstName(request.firstName());
        identity.setLastName(request.lastName());
        identity.setEmail(request.email());
        identity.setTemporaryEmail(request.temporaryEmail());
        return identity;
    }
}
