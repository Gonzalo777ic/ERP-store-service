package com.valeerp.sales;

import com.valeerp.notification.CommercialNotifications;
import com.valeerp.sales.SaleApprovalDtos.CreditCheck;
import com.valeerp.sales.SaleApprovalDtos.DiscountCheck;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Encola las solicitudes de aprobación de crédito y descuento. */
@Component
public class ApprovalRequestNotifier {

    private final CommercialNotifications notifications;

    public ApprovalRequestNotifier(CommercialNotifications notifications) {
        this.notifications = notifications;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void request(Long orderId, String customer, CreditCheck credit, DiscountCheck discount) {
        if (credit != null && credit.exceeded() && !credit.approved()) {
            notifications.creditApproval(orderId, customer, credit.exposure(), credit.creditLimit(),
                    credit.currency());
        }
        if (discount != null && discount.exceeded() && !discount.approved()) {
            notifications.discountApproval(orderId, customer, discount.discountPercent(), discount.maxPercent());
        }
    }

    /** Conserva la solicitud aunque la confirmación se revierta. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyRejected(Long orderId, String customer, CreditCheck credit, DiscountCheck discount) {
        request(orderId, customer, credit, discount);
    }
}
