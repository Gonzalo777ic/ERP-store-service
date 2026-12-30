package com.valeerp.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.kernel.company.CompanyContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Entrega los eventos del outbox al servicio destino con reintentos exponenciales. */
@Component
@EnableScheduling
public class OutboxDispatcher {

    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    static final String EVENTS_PATH = "/api/integration/events";
    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final OutboxRepository repository;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final RestClient client;
    private final int batchSize;
    private final int maxAttempts;
    private final Duration baseDelay;
    private final Duration maxDelay;
    private final Map<String, OutboxRoute> routes;

    public OutboxDispatcher(OutboxRepository repository, ObjectMapper mapper, Clock clock,
                            PlatformTransactionManager transactionManager, List<OutboxRoute> routes,
                            @Value("${valeerp.outbox.target-url}") String targetUrl,
                            @Value("${valeerp.integration.token}") String token,
                            @Value("${valeerp.outbox.timeout}") Duration timeout,
                            @Value("${valeerp.outbox.batch-size}") int batchSize,
                            @Value("${valeerp.outbox.max-attempts}") int maxAttempts,
                            @Value("${valeerp.outbox.retry-delay}") Duration baseDelay,
                            @Value("${valeerp.outbox.max-retry-delay}") Duration maxDelay) {
        this.repository = repository;
        this.routes = routes.stream().collect(Collectors.toMap(OutboxRoute::eventType, Function.identity()));
        this.mapper = mapper;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        this.client = RestClient.builder()
                .baseUrl(targetUrl)
                .requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token)
                .build();
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
        this.baseDelay = baseDelay;
        this.maxDelay = maxDelay;
    }

    @Scheduled(fixedDelayString = "${valeerp.outbox.poll-interval}",
            initialDelayString = "${valeerp.outbox.initial-delay}")
    public void dispatch() {
        for (Long id : repository.findDueIds(clock.instant(), PageRequest.of(0, batchSize))) {
            try {
                transaction.executeWithoutResult(status -> deliver(id));
            } catch (RuntimeException ex) {
                log.warn("No se pudo procesar el evento de outbox {}", id, ex);
            }
        }
    }

    private void deliver(Long id) {
        OutboxMessage message = repository.findForUpdate(id).orElse(null);
        Instant now = clock.instant();
        if (message == null || message.getStatus() != OutboxStatus.PENDING
                || message.getNextAttemptAt().isAfter(now)) {
            return;
        }
        try {
            OutboxEnvelope envelope = new OutboxEnvelope(message.getEventId(), message.getEventType(),
                    message.getAggregateKey(), mapper.readTree(message.getPayload()), message.getCompanyId());
            OutboxRoute route = routes.get(message.getEventType());
            if (route != null) {
                route.deliver(envelope);
            } else {
                client.post().uri(EVENTS_PATH)
                        .header(CompanyContext.HEADER, String.valueOf(message.getCompanyId()))
                        .body(envelope).retrieve().toBodilessEntity();
            }
            message.markDelivered(clock.instant());
        } catch (JsonProcessingException | RuntimeException ex) {
            message.markFailedAttempt(ex.getMessage(), clock.instant(), maxAttempts, baseDelay, maxDelay);
            log.warn("Entrega fallida del evento {} (intento {}): {}", message.getEventId(),
                    message.getAttempts(), ex.getMessage());
        }
        repository.save(message);
    }
}
