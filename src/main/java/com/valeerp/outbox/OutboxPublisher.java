package com.valeerp.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Registra un evento en el outbox dentro de la transacción en curso. */
@Component
public class OutboxPublisher {

    private final OutboxRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;

    public OutboxPublisher(OutboxRepository repository, ObjectMapper mapper, Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String publish(String eventType, String aggregateKey, Object payload) {
        try {
            JsonNode body = mapper.valueToTree(payload);
            Long companyId = CompanyContext.current();
            if (body instanceof ObjectNode node) {
                JsonNode declared = node.get("companyId");
                if (declared != null && declared.canConvertToLong() && declared.asLong() > 0) {
                    CompanyContext.ensureActive(declared.asLong());
                    companyId = declared.asLong();
                } else {
                    node.put("companyId", companyId);
                }
            }
            OutboxMessage message = OutboxMessage.create(eventType, aggregateKey,
                    mapper.writeValueAsString(body), clock.instant());
            message.ownedBy(companyId);
            return repository.save(message).getEventId();
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("No se pudo serializar el evento " + eventType, ex);
        }
    }
}
