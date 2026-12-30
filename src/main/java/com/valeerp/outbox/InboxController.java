package com.valeerp.outbox;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyContext;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Recibe eventos del outbox de otro servicio y los aplica una sola vez. */
@RestController
public class InboxController {

    private final Map<String, IntegrationEventHandler> handlers = new HashMap<>();
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public InboxController(List<IntegrationEventHandler> handlers, JdbcTemplate jdbc, Clock clock) {
        for (IntegrationEventHandler handler : handlers) {
            for (String type : handler.eventTypes()) {
                this.handlers.put(type, handler);
            }
        }
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @PostMapping(OutboxDispatcher.EVENTS_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void receive(@RequestBody OutboxEnvelope envelope) {
        if (envelope.eventId() == null || envelope.eventType() == null || envelope.payload() == null) {
            throw new DomainException("Evento de integración incompleto");
        }
        IntegrationEventHandler handler = handlers.get(envelope.eventType());
        if (handler == null) {
            throw new DomainException("Tipo de evento desconocido: " + envelope.eventType());
        }
        Long declared = envelope.resolvedCompany();
        Long companyId = declared == null ? CompanyContext.current() : CompanyContext.require(declared);
        CompanyContext.bind(companyId);
        int inserted = jdbc.update("""
                INSERT INTO inbox_events (event_id, event_type, received_at, company_id) VALUES (?, ?, ?, ?)
                ON CONFLICT (event_id) DO NOTHING
                """, envelope.eventId(), envelope.eventType(), Timestamp.from(clock.instant()), companyId);
        if (inserted == 1) {
            handler.handle(envelope.eventType(), envelope.payload());
        }
    }
}
