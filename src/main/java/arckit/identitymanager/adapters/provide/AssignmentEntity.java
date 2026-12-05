// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import org.hibernate.annotations.TenantId;
import jakarta.persistence.Column;
import java.time.LocalDate;
import java.time.OffsetDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import arckit.identitymanager.domain.model.AssignmentSource;

@Entity
@Data
@Table(name = "assignment")
public class AssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private Long identityId;

    private Long contractId;

    @Enumerated(EnumType.STRING)
    private AssignmentSource source;

    private String activityName;

    private String roleName;

    private String accountType;

    private String reason;

    private LocalDate startDate;

    private LocalDate endDate;

    private OffsetDateTime createdAt;
}
