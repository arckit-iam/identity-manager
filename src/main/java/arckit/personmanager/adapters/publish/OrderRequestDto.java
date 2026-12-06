// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.publish;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import arckit.personmanager.domain.model.AccountOrder;
import arckit.personmanager.domain.model.AssignmentOrder;

/**
 * Ordre tel que reçu par arc-publisher : corps de {@code POST /orders}, ou message Kafka à plat
 * (avec {@code operation}) sur le topic des ordres.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderRequestDto {

    private static final String TARGET_TYPE = "IDENTITY";
    private static final String ASSIGNMENT_TARGET_TYPE = "ASSIGNMENT";

    private String operation;
    private UUID id;
    private String action;
    private String targetType;
    private String identityId;
    private String identityName;
    private String targetSystem;
    private String accountType;
    private String entitlementId;
    private String entitlementName;
    private String source;
    private Map<String, String> attributes;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private OffsetDateTime executeAt;
    private String correlationId;

    /** Attribut d'état du compte : activer ou désactiver est une modification ({@code MODIFY}) de cet attribut. */
    static final String ACCOUNT_ENABLED = "accountEnabled";

    /** {@code defaultTarget} sert aux ordres qui ne désignent aucun annuaire. */
    public static OrderRequestDto from(AccountOrder order, String defaultTarget, String source) {
        OrderRequestDto dto = new OrderRequestDto();
        dto.id = order.id();
        dto.targetType = TARGET_TYPE;
        dto.identityId = order.identifier();
        dto.identityName = order.identifier();
        dto.targetSystem = order.targetSystem() != null ? order.targetSystem() : defaultTarget;
        dto.accountType = order.accountType();
        dto.source = source;
        Map<String, String> attributes = new HashMap<>();
        switch (order.action()) {
            case ENABLE, DISABLE -> {
                dto.action = "MODIFY";
                attributes.put(ACCOUNT_ENABLED, String.valueOf(order.action() == AccountOrder.Action.ENABLE));
            }
            default -> {
                dto.action = order.action().name();
                if (order.identity() != null) {
                    attributes.put("employeeId", order.identity());
                }
                if (order.metadata() != null) {
                    order.metadata().forEach((key, value) -> attributes.put("metadata." + key, String.valueOf(value)));
                }
                if (order.action() == AccountOrder.Action.CREATE && !order.enabled()) {
                    attributes.put(ACCOUNT_ENABLED, "false");
                }
                if (order.action() == AccountOrder.Action.CREATE) {
                    order.routing().forEach((key, value) -> {
                        if (value != null && !value.isBlank()) {
                            attributes.put(key, value);
                        }
                    });
                }
            }
        }
        dto.attributes = attributes;
        dto.executeAt = order.executeAt();
        dto.correlationId = order.correlationId();
        return dto;
    }

    /**
     * Ordre d'appartenance : {@code identityId} est le compte, {@code targetSystem} le système du droit (le groupe),
     * ajout = CREATE, retrait = DELETE.
     */
    public static OrderRequestDto from(AssignmentOrder order, String source) {
        OrderRequestDto dto = new OrderRequestDto();
        dto.id = order.id();
        dto.action = order.action() == AssignmentOrder.Action.ADD ? "CREATE" : "DELETE";
        dto.targetType = ASSIGNMENT_TARGET_TYPE;
        dto.identityId = order.account();
        dto.identityName = order.account();
        dto.targetSystem = order.entitlement().system();
        dto.accountType = order.accountType();
        dto.entitlementId = order.entitlement().name();
        dto.entitlementName = order.entitlement().name();
        dto.source = source;
        dto.executeAt = order.executeAt();
        dto.correlationId = order.correlationId();
        return dto;
    }

    public String getOperation() { return operation; }
    public void setOperation(String operation) { this.operation = operation; }
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getTargetType() { return targetType; }
    public void setTargetType(String targetType) { this.targetType = targetType; }
    public String getIdentityId() { return identityId; }
    public void setIdentityId(String identityId) { this.identityId = identityId; }
    public String getIdentityName() { return identityName; }
    public void setIdentityName(String identityName) { this.identityName = identityName; }
    public String getTargetSystem() { return targetSystem; }
    public void setTargetSystem(String targetSystem) { this.targetSystem = targetSystem; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public String getEntitlementId() { return entitlementId; }
    public void setEntitlementId(String entitlementId) { this.entitlementId = entitlementId; }
    public String getEntitlementName() { return entitlementName; }
    public void setEntitlementName(String entitlementName) { this.entitlementName = entitlementName; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Map<String, String> getAttributes() { return attributes; }
    public void setAttributes(Map<String, String> attributes) { this.attributes = attributes; }
    public OffsetDateTime getExecuteAt() { return executeAt; }
    public void setExecuteAt(OffsetDateTime executeAt) { this.executeAt = executeAt; }
    public String getCorrelationId() { return correlationId; }
    public void setCorrelationId(String correlationId) { this.correlationId = correlationId; }
}
