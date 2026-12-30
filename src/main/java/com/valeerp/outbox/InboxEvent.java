package com.valeerp.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;

/** Evento ya aplicado por este servicio; evita procesarlo dos veces. */
@Entity
@Table(name = "inbox_events")
public class InboxEvent {

    @Id
    @Column(name = "event_id", length = 36)
    private String eventId;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "company_id")
    private Long companyId;

    protected InboxEvent() {
    }

    public String getEventId() {
        return eventId;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof InboxEvent event && eventId != null && eventId.equals(event.eventId));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(eventId);
    }
}
