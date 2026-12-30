package com.valeerp.notification;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxPublisher;
import com.valeerp.outbox.OutboxRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Encola notificaciones en el outbox; el despachador las entrega a identidad. */
@Component
public class NotificationPublisher {

    private static final String KEY_PREFIX = "notification:";

    private final OutboxPublisher outbox;
    private final OutboxRepository repository;

    public NotificationPublisher(OutboxPublisher outbox, OutboxRepository repository) {
        this.outbox = outbox;
        this.repository = repository;
    }

    public record Notice(NotificationType type, String key, String title, String body, String link) {
    }

    /** Encola una sola vez por clave y compañía para quienes tienen el permiso. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void toPermission(Notice notice, String permission) {
        enqueue(notice, List.of(), permission, null);
    }

    /** Encola para un usuario; si identidad no lo reconoce en la compañía, usa el permiso de respaldo. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void toUser(Notice notice, Long userId, String fallbackPermission) {
        if (userId == null) {
            enqueue(notice, List.of(), fallbackPermission, null);
        } else {
            enqueue(notice, List.of(userId), null, fallbackPermission);
        }
    }

    private void enqueue(Notice notice, List<Long> userIds, String permission, String fallback) {
        Long companyId = CompanyContext.current();
        NotificationMessage message = new NotificationMessage(companyId, notice.type(), notice.title(),
                notice.body(), notice.link(), NotificationMessage.SOURCE_SERVICE,
                companyId + ":" + notice.key(), List.of(), permission);
        String aggregateKey = KEY_PREFIX + message.sourceKey();
        if (repository.existsByEventTypeAndAggregateKey(IntegrationEvents.NOTIFICATION, aggregateKey)) {
            return;
        }
        outbox.publish(IntegrationEvents.NOTIFICATION, aggregateKey,
                new PendingNotification(companyId, message, userIds, fallback));
    }
}
