package com.valeerp.outbox;

import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Evento pendiente de entrega a otro servicio, guardado en la misma transacción del negocio. */
@Entity
@Table(name = "outbox_messages", indexes = {
        @Index(name = "outbox_messages_status_next", columnList = "status, next_attempt_at"),
        @Index(name = "outbox_messages_aggregate", columnList = "aggregate_key, id")
})
public class OutboxMessage {

    static final int ERROR_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private long version;

    @Column(name = "event_id", nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "aggregate_key", nullable = false, length = 120)
    private String aggregateKey;

    @Column(name = "company_id", updatable = false)
    private Long companyId;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OutboxStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = ERROR_MAX_LENGTH)
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    protected OutboxMessage() {
    }

    public static OutboxMessage create(String eventType, String aggregateKey, String payload, Instant now) {
        OutboxMessage message = new OutboxMessage();
        message.eventId = UUID.randomUUID().toString();
        message.eventType = eventType;
        message.aggregateKey = aggregateKey;
        message.payload = payload;
        message.status = OutboxStatus.PENDING;
        message.createdAt = now;
        message.nextAttemptAt = now;
        return message;
    }

    void ownedBy(Long companyId) {
        this.companyId = companyId;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public void markDelivered(Instant now) {
        attempts++;
        status = OutboxStatus.DELIVERED;
        deliveredAt = now;
        lastError = null;
    }

    public void markFailedAttempt(String error, Instant now, int maxAttempts, Duration baseDelay, Duration maxDelay) {
        attempts++;
        String value = error == null ? "Error de entrega" : error;
        lastError = value.length() > ERROR_MAX_LENGTH ? value.substring(0, ERROR_MAX_LENGTH) : value;
        if (attempts >= maxAttempts) {
            status = OutboxStatus.FAILED;
            return;
        }
        long factor = 1L << Math.min(attempts - 1, 20);
        Duration delay = baseDelay.multipliedBy(factor);
        nextAttemptAt = now.plus(delay.compareTo(maxDelay) > 0 ? maxDelay : delay);
    }

    public void retry(Instant now) {
        if (status == OutboxStatus.DELIVERED) {
            throw new DomainException("El evento ya fue entregado");
        }
        status = OutboxStatus.PENDING;
        attempts = 0;
        nextAttemptAt = now;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public String getAggregateKey() {
        return aggregateKey;
    }

    public String getPayload() {
        return payload;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof OutboxMessage message && id != null && id.equals(message.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
