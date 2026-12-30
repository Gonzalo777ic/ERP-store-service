package com.valeerp.kernel.idempotency;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** Resultado registrado de una operación idempotente. */
@Entity
@Table(name = "idempotency_records", uniqueConstraints = @UniqueConstraint(
        name = "idempotency_records_scope_uk",
        columnNames = {"company_id", "actor", "operation", "idempotency_key"}))
public class IdempotencyRecord extends DomainEntity {

    static final int KEY_MAX = 120;
    static final int OPERATION_MAX = 160;

    public enum Status { IN_PROGRESS, COMPLETED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 180)
    private String actor;

    @Column(nullable = false, length = OPERATION_MAX)
    private String operation;

    @Column(name = "idempotency_key", nullable = false, length = KEY_MAX)
    private String key;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status;

    @Column(name = "response_status")
    private Integer responseStatus;

    @Column(name = "response_type", length = 120)
    private String responseType;

    @Column(name = "response_body", columnDefinition = "text")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected IdempotencyRecord() {
    }

    @Override
    public Long getId() {
        return id;
    }
}
