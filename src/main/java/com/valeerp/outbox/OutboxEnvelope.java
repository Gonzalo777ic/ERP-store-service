package com.valeerp.outbox;

import com.fasterxml.jackson.databind.JsonNode;

/** Contrato de transporte entre servicios. */
public record OutboxEnvelope(String eventId, String eventType, String aggregateKey, JsonNode payload,
                             Long companyId) {

    /** Compañía del evento: la del sobre o, en su defecto, la del contenido. */
    public Long resolvedCompany() {
        if (companyId != null) {
            return companyId;
        }
        JsonNode value = payload == null ? null : payload.get("companyId");
        return value != null && value.canConvertToLong() && value.asLong() > 0 ? value.asLong() : null;
    }
}
