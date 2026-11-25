// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package secop.idm1.adapters.expose;

import java.util.List;

import org.springframework.stereotype.Component;

import secop.idm1.domain.model.Account;
import secop.idm1.domain.model.AccountType;
import secop.idm1.domain.model.Activity;
import secop.idm1.domain.model.ActivityLine;
import secop.idm1.domain.model.Assignment;
import secop.idm1.domain.model.Contract;
import secop.idm1.domain.model.ContractType;
import secop.idm1.domain.model.EffectiveRight;
import secop.idm1.domain.model.EntitlementRef;
import secop.idm1.domain.model.Identity;
import secop.idm1.domain.model.Role;

@Component
public class DtoMapper {

    public AccountDto toDto(Account account) {
        return new AccountDto(account.getIdentifier(), account.getType(), account.getIdentity(),
                account.getSource() == null ? null : account.getSource().name(), account.getMetadata(),
                account.getStartDate(), account.getEndDate(), account.getOrderId(), account.getEndOrderId(),
                account.getCreatedAt());
    }

    public AccountTypeDto toDto(AccountType type) {
        return new AccountTypeDto(type.name(), type.kind().name(), type.pattern().pattern(),
                type.metadata().stream()
                        .map(f -> new AccountTypeDto.MetadataFieldDto(f.name(), f.type().name(), f.required()))
                        .toList(),
                type.identityTemplate(), type.identifierTemplate());
    }

    public ContractDto toDto(Contract contract) {
        return new ContractDto(contract.getId(), contract.getEmployeeId(), contract.getType(), contract.getStartDate(),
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
                role.getCreatedAt());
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
                identity.getEmail(), identity.getCreatedAt());
    }

    public Identity toDomain(IdentityRequest request) {
        Identity identity = new Identity();
        identity.setFirstName(request.firstName());
        identity.setLastName(request.lastName());
        identity.setEmail(request.email());
        return identity;
    }
}
