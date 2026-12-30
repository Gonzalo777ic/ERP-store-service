package com.valeerp.notification;

import java.util.List;

/** Contrato de ingesta de notificaciones publicado por identidad. */
public record NotificationMessage(
        Long companyId,
        NotificationType type,
        String title,
        String body,
        String link,
        String sourceService,
        String sourceKey,
        List<String> recipientSubjects,
        String recipientPermission
) {

    public static final String SOURCE_SERVICE = "commercial";
    static final int TITLE_MAX = 160;
    static final int BODY_MAX = 1000;
    /** Deja espacio para el prefijo de la clave de agregado del outbox. */
    static final int SOURCE_KEY_MAX = 100;

    public NotificationMessage {
        title = clip(title, TITLE_MAX);
        body = clip(body, BODY_MAX);
        sourceKey = clip(sourceKey, SOURCE_KEY_MAX);
        recipientSubjects = recipientSubjects == null ? List.of() : List.copyOf(recipientSubjects);
    }

    private static String clip(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
