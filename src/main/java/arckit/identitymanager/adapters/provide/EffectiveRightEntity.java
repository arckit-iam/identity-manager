// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import org.hibernate.annotations.TenantId;
import jakarta.persistence.Column;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(name = "effective_right")
public class EffectiveRightEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private Long identityId;

    private String roleName;

    private String accountType;

    private String accountIdentifier;

    private LocalDate startDate;

    private LocalDate endDate;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<UUID> addOrderIds = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    private List<UUID> removeOrderIds = new ArrayList<>();

    private OffsetDateTime createdAt;
}
