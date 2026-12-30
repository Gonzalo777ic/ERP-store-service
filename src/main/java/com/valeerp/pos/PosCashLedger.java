package com.valeerp.pos;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementType;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.CashSession;
import com.valeerp.treasury.CashSessionRepository;
import com.valeerp.treasury.CashSessionStatus;
import com.valeerp.treasury.TreasuryCashMovementService;
import com.valeerp.treasury.TreasuryPolicy;
import org.springframework.stereotype.Component;

import java.util.List;

/** Refleja cobros, anulaciones y devoluciones POS en el libro de caja. */
@Component
public class PosCashLedger {

    private final CashSessionRepository sessionRepository;
    private final TreasuryCashMovementService movementService;
    private final PaymentMethodService paymentMethodService;

    public PosCashLedger(CashSessionRepository sessionRepository,
                         TreasuryCashMovementService movementService,
                         PaymentMethodService paymentMethodService) {
        this.sessionRepository = sessionRepository;
        this.movementService = movementService;
        this.paymentMethodService = paymentMethodService;
    }

    /** Valida la sesión indicada o toma la abierta de la caja del POS. */
    public Long resolveSessionId(PosConfig config, Long requestedSessionId) {
        if (requestedSessionId == null) {
            return sessionRepository.findByCashRegisterIdAndStatus(config.getCashRegisterId(), CashSessionStatus.OPEN)
                    .map(CashSession::getId)
                    .orElse(null);
        }
        CashSession session = requireSession(requestedSessionId);
        if (!session.getCashRegisterId().equals(config.getCashRegisterId())) {
            throw new DomainException("La sesión de caja no pertenece a la caja del POS");
        }
        if (!session.isOpen()) {
            throw new DomainException("La sesión de caja está cerrada");
        }
        if (!session.getCurrencyCode().equals(config.getCurrency())) {
            throw new DomainException("La moneda de la sesión de caja no coincide con la del POS");
        }
        return session.getId();
    }

    public void recordSale(PosTicket ticket) {
        if (ticket.getCashSessionId() == null) {
            return;
        }
        CashSession session = requireSession(ticket.getCashSessionId());
        for (PosTicketPayment payment : ticket.getPayments()) {
            movementService.recordOnSession(
                    session,
                    CashMovementType.INCOME,
                    payment.money(),
                    methodOf(payment.getPaymentMethodId()),
                    "Cobro ticket POS #" + ticket.getId(),
                    TreasuryPolicy.SOURCE_POS_TICKET,
                    ticket.getId()
            );
        }
    }

    public void reverseSale(PosTicket ticket, String reason) {
        List<CashMovement> sales = saleMovements(ticket);
        if (sales.isEmpty()) {
            return;
        }
        CashSession target = reversalSession(ticket);
        for (CashMovement sale : sales) {
            if (target.getId().equals(sale.getCashSessionId())) {
                movementService.voidMovement(sale.getId(), concept("Anulación ticket POS #" + ticket.getId(), reason));
            } else {
                movementService.recordOnSession(
                        target,
                        CashMovementType.EXPENSE,
                        sale.money(),
                        sale.getPaymentMethod(),
                        concept("Anulación ticket POS #" + ticket.getId(), reason),
                        TreasuryPolicy.SOURCE_POS_TICKET,
                        ticket.getId()
                );
            }
        }
    }

    public void recordRefund(PosTicket ticket, PosReturn posReturn) {
        Money refund = posReturn.refundMoney();
        List<CashMovement> sales = saleMovements(ticket);
        if (sales.isEmpty() || !refund.isPositive()) {
            return;
        }
        CashSession target = reversalSession(ticket);
        String text = concept("Devolución POS #" + posReturn.getId() + " del ticket #" + ticket.getId(),
                posReturn.getReason());
        Money total = sales.stream().map(CashMovement::money).reduce(Money.zero(refund.currency()), Money::plus);
        Money remaining = refund;
        for (int i = 0; i < sales.size(); i++) {
            CashMovement sale = sales.get(i);
            Money share = i == sales.size() - 1
                    ? remaining
                    : Money.of(refund.amount().multiply(sale.money().amount())
                            .divide(total.amount(), Money.SCALE, Money.ROUNDING), refund.currency())
                    .cappedAt(remaining);
            remaining = remaining.minus(share);
            if (share.isPositive()) {
                movementService.recordOnSession(target, CashMovementType.EXPENSE, share, sale.getPaymentMethod(),
                        text, TreasuryPolicy.SOURCE_POS_RETURN, posReturn.getId());
            }
        }
    }

    private List<CashMovement> saleMovements(PosTicket ticket) {
        return movementService.activeBySource(TreasuryPolicy.SOURCE_POS_TICKET, ticket.getId()).stream()
                .filter(movement -> movement.getType() == CashMovementType.INCOME)
                .toList();
    }

    /** Usa la sesión del ticket si sigue abierta; si no, la sesión abierta actual de esa caja. */
    private CashSession reversalSession(PosTicket ticket) {
        CashSession original = requireSession(ticket.getCashSessionId());
        if (original.isOpen()) {
            return original;
        }
        return sessionRepository.findByCashRegisterIdAndStatus(original.getCashRegisterId(), CashSessionStatus.OPEN)
                .orElseThrow(() -> new DomainException(
                        "Abre una sesión en la caja del POS para registrar la salida de efectivo"));
    }

    private CashSession requireSession(Long id) {
        return sessionRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Sesión de caja no encontrada"));
    }

    private PaymentMethod methodOf(Long id) {
        return paymentMethodService.requireHistorical(id);
    }

    private static String concept(String prefix, String reason) {
        String text = reason == null || reason.isBlank() ? prefix : prefix + ": " + reason.trim();
        return text.length() > TreasuryPolicy.CONCEPT_MAX_LENGTH
                ? text.substring(0, TreasuryPolicy.CONCEPT_MAX_LENGTH)
                : text;
    }
}
