package com.valeerp.pos;

import com.valeerp.kernel.Money;
import com.valeerp.sales.SaleLedgerEvent;
import com.valeerp.treasury.SettlementEvent;
import com.valeerp.treasury.TreasuryPolicy;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Publica los hechos contables de tickets y devoluciones POS. */
@Component
public class PosAccountingEvents {

    private final ApplicationEventPublisher events;

    public PosAccountingEvents(ApplicationEventPublisher events) {
        this.events = events;
    }

    public void posted(PosTicket ticket) {
        LocalDate date = TreasuryPolicy.today(ticket.getPostedAt());
        events.publishEvent(SaleLedgerEvent.posted(SaleLedgerEvent.Source.POS, ticket.getId(), ticket.getCompanyId(),
                date, ticket.totalMoney(), ticket.taxMoney()));
        for (PosTicketPayment payment : ticket.getPayments()) {
            events.publishEvent(SettlementEvent.collection(SettlementEvent.Source.POS, payment.getId(),
                    ticket.getCompanyId(), date, payment.money(), payment.getPaymentMethodId(),
                    "Cobro ticket POS #" + ticket.getId()));
        }
    }

    public void voided(PosTicket ticket) {
        events.publishEvent(SaleLedgerEvent.reversal(SaleLedgerEvent.Source.POS, ticket.getId(), ticket.getCompanyId()));
        for (PosTicketPayment payment : ticket.getPayments()) {
            events.publishEvent(SettlementEvent.reversal(SettlementEvent.Direction.COLLECTION,
                    SettlementEvent.Source.POS, payment.getId(), ticket.getCompanyId()));
        }
    }

    public void refunded(PosTicket ticket, PosReturn posReturn) {
        Money refund = posReturn.refundMoney();
        if (!refund.isPositive()) {
            return;
        }
        LocalDate date = TreasuryPolicy.today(posReturn.getConfirmedAt());
        Money tax = Money.zero(refund.currency());
        for (PosReturnLine line : posReturn.getLines()) {
            PosTicketLine original = ticket.requireLine(line.getTicketLineId());
            tax = tax.plus(SaleLedgerEvent.proportionalTax(line.refundMoney(), original.netMoney().amount(),
                    original.taxMoney().amount()));
        }
        events.publishEvent(SaleLedgerEvent.posted(SaleLedgerEvent.Source.POS_RETURN, posReturn.getId(),
                ticket.getCompanyId(), date, refund, tax.cappedAt(refund)));
        Long methodId = ticket.getPayments().isEmpty() ? null : ticket.getPayments().get(0).getPaymentMethodId();
        events.publishEvent(SettlementEvent.collection(SettlementEvent.Source.POS_REFUND, posReturn.getId(),
                ticket.getCompanyId(), date, refund, methodId, "Reembolso devolución POS #" + posReturn.getId()));
    }
}
