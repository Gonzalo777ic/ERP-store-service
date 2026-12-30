package com.valeerp.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "valeerp.notifications")
public record NotificationProperties(
        int dueWindowDays,
        int quotationWindowDays,
        String approvalPermission,
        String receivablePermission,
        String payablePermission,
        String quotationPermission,
        String crmPermission,
        String helpdeskPermission,
        String projectPermission
) {
}
