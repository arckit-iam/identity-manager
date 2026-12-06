// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.TenantId;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(name = "right_request")
public class RightRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private String employeeId;
    private Long contractId;
    private String activityName;
    private String roleName;
    private String accountType;
    private String reason;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String requestedBy;
    /** Valideurs exigés, séparés par des virgules. */
    private String levels;
    private int levelIndex;
    private String driftSystem;
    private String driftEntitlement;
    private String driftMember;
    private Long assignmentId;
    private OffsetDateTime createdAt;
    private OffsetDateTime decidedAt;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "right_request_decision", joinColumns = @JoinColumn(name = "request_id"))
    @OrderBy("decidedAt")
    private List<RightRequestDecisionEmbeddable> decisions = new ArrayList<>();
}
