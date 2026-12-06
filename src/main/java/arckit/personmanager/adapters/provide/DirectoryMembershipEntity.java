// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import java.time.OffsetDateTime;

import org.hibernate.annotations.TenantId;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Data
@Table(name = "directory_membership")
public class DirectoryMembershipEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private String system;

    private String member;

    private String memberDisplayName;

    private String entitlement;

    private String origin;

    private boolean present;

    private String lastEventId;

    private String lastEventType;

    private OffsetDateTime lastEventAt;
    private String exceptionReason;
    private String exceptionBy;
    private OffsetDateTime exceptionAt;
}
