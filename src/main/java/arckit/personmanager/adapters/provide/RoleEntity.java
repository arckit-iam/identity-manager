// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.personmanager.adapters.provide;

import org.hibernate.annotations.TenantId;
import jakarta.persistence.Column;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import lombok.Data;
import arckit.personmanager.domain.model.Scope;

@Entity
@Data
@Table(name = "role")
public class RoleEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private String name;

    private String description;

    @Enumerated(EnumType.STRING)
    private Scope scope;

    private String accountType;
    private Integer createLeadDays;
    private Integer enableLeadDays;
    private Integer disableDelayDays;
    private Integer deleteDelayDays;
    /** Niveaux de validation séparés par des virgules ({@code null} : aucun). */
    private String validationLevels;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "role_entitlement", joinColumns = @JoinColumn(name = "role_id"))
    private Set<RoleEntitlementEmbeddable> entitlements = new LinkedHashSet<>();

    private OffsetDateTime createdAt;
}
