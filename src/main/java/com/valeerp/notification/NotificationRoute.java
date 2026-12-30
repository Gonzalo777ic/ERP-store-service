package com.valeerp.notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.kernel.access.IdentityAccessDirectory;
import com.valeerp.kernel.access.IdentityAccessDirectory.IdentityAccess;
import com.valeerp.kernel.access.IdentityAccessProperties;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxEnvelope;
import com.valeerp.outbox.OutboxRoute;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Entrega las notificaciones del outbox a identidad. */
@Component
public class NotificationRoute implements OutboxRoute {

    private static final String INTEGRATION_HEADER = "X-ValeERP-Integration";

    private final RestClient client;
    private final String path;
    private final IdentityAccessDirectory identity;
    private final ObjectMapper mapper;

    public NotificationRoute(IdentityAccessProperties properties, IdentityAccessDirectory identity,
                             ObjectMapper mapper,
                             @Value("${valeerp.identity.notifications-path}") String path,
                             @Value("${valeerp.integration.token}") String token) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.timeout());
        factory.setReadTimeout(properties.timeout());
        this.client = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory)
                .defaultHeader(INTEGRATION_HEADER, token).build();
        this.path = path;
        this.identity = identity;
        this.mapper = mapper;
    }

    @Override
    public String eventType() {
        return IntegrationEvents.NOTIFICATION;
    }

    @Override
    public void deliver(OutboxEnvelope envelope) {
        PendingNotification pending;
        try {
            pending = mapper.treeToValue(envelope.payload(), PendingNotification.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Notificación ilegible en el outbox", ex);
        }
        Long companyId = envelope.resolvedCompany();
        NotificationMessage message = resolve(pending, companyId);
        client.post().uri(path)
                .header(CompanyContext.HEADER, String.valueOf(companyId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(message).retrieve().toBodilessEntity();
    }

    private NotificationMessage resolve(PendingNotification pending, Long companyId) {
        NotificationMessage m = pending.message();
        List<String> subjects = new ArrayList<>(m.recipientSubjects());
        List<Long> userIds = pending.recipientUserIds() == null ? List.of() : pending.recipientUserIds();
        for (Long userId : userIds) {
            identity.accessOfUser(userId)
                    .filter(access -> access.companies().stream()
                            .anyMatch(membership -> companyId.equals(membership.companyId())))
                    .map(NotificationRoute::subjectOf)
                    .ifPresent(subjects::add);
        }
        String permission = m.recipientPermission();
        if (subjects.isEmpty() && permission == null) {
            permission = pending.fallbackPermission();
        }
        return new NotificationMessage(companyId, m.type(), m.title(), m.body(), m.link(), m.sourceService(),
                m.sourceKey(), subjects, permission);
    }

    private static String subjectOf(IdentityAccess access) {
        return Stream.of(access.username(), access.email(), access.auth0Id())
                .filter(Objects::nonNull)
                .filter(value -> !value.isBlank())
                .findFirst()
                .orElse(null);
    }
}
