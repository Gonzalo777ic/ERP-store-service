package com.valeerp.notification;

import java.util.List;

/** Notificación encolada; los ids de usuario se traducen a sujetos al entregarla. */
public record PendingNotification(Long companyId, NotificationMessage message, List<Long> recipientUserIds,
                                  String fallbackPermission) {
}
