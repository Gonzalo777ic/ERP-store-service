package com.valeerp.treasury;

import com.valeerp.payable.AccountsPayableService;
import com.valeerp.store.service.model.CashMovement;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** Devuelve el saldo de la CxP cuando se anula el movimiento de un pago masivo. */
@Component
public class MassVendorPaymentReversal {

    private final MassVendorPaymentRepository repository;
    private final AccountsPayableService payableService;
    private final ApplicationEventPublisher events;

    public MassVendorPaymentReversal(MassVendorPaymentRepository repository, AccountsPayableService payableService,
                                     ApplicationEventPublisher events) {
        this.events = events;
        this.repository = repository;
        this.payableService = payableService;
    }

    public void reverse(CashMovement movement) {
        if (movement.getSourceDocumentId() == null) {
            return;
        }
        repository.findById(movement.getSourceDocumentId()).ifPresent(batch -> batch.getLines().stream()
                .filter(line -> movement.getId().equals(line.getCashMovementId()))
                .forEach(line -> {
                    if (line.getPayablePaymentId() != null) {
                        payableService.reverseTreasuryPayment(line.getPayableDocumentId(), line.getPayablePaymentId());
                    } else {
                        events.publishEvent(SettlementEvent.reversal(SettlementEvent.Direction.PAYMENT,
                                SettlementEvent.Source.MASS_PAYMENT, movement.getId(), batch.getCompanyId()));
                    }
                }));
    }
}
