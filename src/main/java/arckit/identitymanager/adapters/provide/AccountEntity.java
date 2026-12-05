// SPDX-FileCopyrightText: 2026 Dédale Solutions
// SPDX-License-Identifier: EUPL-1.2

package arckit.identitymanager.adapters.provide;

import org.hibernate.annotations.TenantId;
import jakarta.persistence.Column;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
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
@Table(name = "account")
public class AccountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "company", nullable = false, updatable = false)
    private String company;

    private String identifier;

    private String type;

    private String directory;

    private Long identityId;

    private String source;

    /** Champs libres, validés par le type de compte : stockés en JSONB, sans migration à chaque nouveau champ. */
    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> metadata = new HashMap<>();

    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate enableDate;
    private LocalDate disableDate;
    private UUID orderId;
    private UUID endOrderId;
    private UUID enableOrderId;
    private UUID disableOrderId;

    private OffsetDateTime createdAt;
}
