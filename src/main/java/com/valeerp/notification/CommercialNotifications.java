package com.valeerp.notification;

import com.valeerp.kernel.ErpLinks;
import com.valeerp.kernel.Money;
import com.valeerp.notification.NotificationPublisher.Notice;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/** Traduce hechos comerciales en notificaciones para identidad. */
@Component
@EnableConfigurationProperties(NotificationProperties.class)
public class CommercialNotifications {

    private static final String SEPARATOR = " · ";

    private final NotificationPublisher publisher;
    private final NotificationProperties properties;

    public CommercialNotifications(NotificationPublisher publisher, NotificationProperties properties) {
        this.publisher = publisher;
        this.properties = properties;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void creditApproval(Long orderId, String customer, BigDecimal exposure, BigDecimal limit,
                               String currency) {
        publisher.toPermission(new Notice(NotificationType.APPROVAL, "credit-approval:" + orderId,
                "Cotización #" + orderId + " requiere autorización de crédito",
                customer + SEPARATOR + "Exposición " + currency + " " + exposure.toPlainString()
                        + " de un límite de " + limit.toPlainString(),
                ErpLinks.quotation(orderId)), properties.approvalPermission());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void discountApproval(Long orderId, String customer, BigDecimal percent, BigDecimal max) {
        publisher.toPermission(new Notice(NotificationType.APPROVAL, "discount-approval:" + orderId,
                "Cotización #" + orderId + " requiere aprobación de descuento",
                customer + SEPARATOR + "Descuento " + percent.toPlainString() + "% (máximo "
                        + max.toPlainString() + "%)",
                ErpLinks.quotation(orderId)), properties.approvalPermission());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void receivableDue(Long id, String number, String customer, LocalDate due, Money balance,
                              boolean overdue) {
        publisher.toPermission(new Notice(NotificationType.DUE_DATE,
                "receivable-" + stage(overdue) + ":" + id + ":" + due,
                "Cuenta por cobrar " + number + dueText(due, overdue),
                customer + SEPARATOR + "Saldo " + money(balance), ErpLinks.receivable(id)),
                properties.receivablePermission());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void payableDue(Long id, String number, String supplier, LocalDate due, Money balance,
                           boolean overdue) {
        publisher.toPermission(new Notice(NotificationType.DUE_DATE,
                "payable-" + stage(overdue) + ":" + id + ":" + due,
                "Cuenta por pagar " + number + dueText(due, overdue),
                supplier + SEPARATOR + "Saldo " + money(balance), ErpLinks.PAYABLES),
                properties.payablePermission());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void quotationExpiring(Long orderId, Long sellerId, String customer, Instant validUntil,
                                  LocalDate day, Money total) {
        publisher.toUser(new Notice(NotificationType.DUE_DATE,
                "quotation-expiry:" + orderId + ":" + validUntil.getEpochSecond(),
                "Cotización #" + orderId + " vence el " + day,
                customer + SEPARATOR + "Total " + money(total), ErpLinks.quotation(orderId)),
                sellerId, properties.quotationPermission());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void crmActivityAssigned(Long id, Long opportunityId, String subject, Long previous, Long assignee,
                                    Instant at) {
        if (reassigned(previous, assignee)) {
            publisher.toUser(new Notice(NotificationType.TASK_ASSIGNED, key("crm-activity", id, assignee, at),
                    "Actividad CRM asignada: " + subject, null, ErpLinks.opportunity(opportunityId)),
                    assignee, properties.crmPermission());
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void ticketAssigned(Long id, String subject, String priority, Long previous, Long assignee,
                               Instant at) {
        if (reassigned(previous, assignee)) {
            publisher.toUser(new Notice(NotificationType.TASK_ASSIGNED, key("ticket", id, assignee, at),
                    "Ticket #" + id + " asignado: " + subject, "Prioridad " + priority, ErpLinks.ticket(id)),
                    assignee, properties.helpdeskPermission());
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void projectTaskAssigned(Long projectId, String project, Long taskId, String task, Long previous,
                                    Long assignee, Instant at) {
        if (reassigned(previous, assignee)) {
            publisher.toUser(new Notice(NotificationType.TASK_ASSIGNED, key("project-task", taskId, assignee, at),
                    "Tarea asignada: " + task, "Proyecto " + project, ErpLinks.project(projectId)),
                    assignee, properties.projectPermission());
        }
    }

    private static boolean reassigned(Long previous, Long assignee) {
        return assignee != null && !Objects.equals(previous, assignee);
    }

    private static String key(String kind, Long id, Long assignee, Instant at) {
        return kind + ":" + id + ":" + assignee + ":" + at.toEpochMilli();
    }

    private static String stage(boolean overdue) {
        return overdue ? "overdue" : "due";
    }

    private static String dueText(LocalDate due, boolean overdue) {
        return (overdue ? " venció el " : " vence el ") + due;
    }

    private static String money(Money money) {
        return money.currency() + " " + money.amount().toPlainString();
    }
}
