package com.valeerp.outbox;

/** Destino alternativo para un tipo de evento del outbox. */
public interface OutboxRoute {

    String eventType();

    void deliver(OutboxEnvelope envelope);
}
