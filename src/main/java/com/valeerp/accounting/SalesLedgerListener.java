package com.valeerp.accounting;

import com.valeerp.accounting.posting.AutoPostingService;
import com.valeerp.accounting.posting.AutoPostingService.Line;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.sales.SaleCancelled;
import com.valeerp.kernel.Money;
import com.valeerp.sales.SaleConfirmed;
import com.valeerp.sales.SaleLedgerEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Contabiliza las ventas en el libro único. Escucha de forma síncrona para que
 * el asiento comparta la transacción de la venta.
 */
@Component
public class SalesLedgerListener {

    private final AutoPostingService posting;

    public SalesLedgerListener(AutoPostingService posting) {
        this.posting = posting;
    }

    @EventListener
    @Transactional
    public void onSaleConfirmed(SaleConfirmed sale) {
        if (!sale.total().isPositive()) {
            return;
        }
        posting.post(PostingKind.SALE, String.valueOf(sale.saleId()), null, sale.saleDate(),
                "Venta " + sale.saleType() + " #" + sale.saleId(),
                List.of(
                        Line.debit(PostingRole.RECEIVABLE, sale.total()),
                        Line.credit(PostingRole.SALES_TAX, sale.tax()),
                        Line.credit(PostingRole.REVENUE, sale.base())));
    }

    @EventListener
    @Transactional
    public void onSaleCancelled(SaleCancelled sale) {
        posting.reverse(PostingKind.SALE, String.valueOf(sale.saleId()), null);
    }

    @EventListener
    @Transactional
    public void onSaleLedger(SaleLedgerEvent event) {
        String source = event.source().key(event.documentId());
        if (event.reversed()) {
            posting.reverse(PostingKind.SALE, source, event.companyId());
            return;
        }
        Money tax = event.tax() == null ? Money.zero(event.total().currency()) : event.tax();
        Money base = event.total().minus(tax);
        boolean refund = event.source().refund();
        String concept = switch (event.source()) {
            case POS -> "Ticket POS #" + event.documentId();
            case POS_RETURN -> "Devolución POS #" + event.documentId();
            case RETURN -> "Devolución de venta #" + event.documentId();
        };
        posting.post(PostingKind.SALE, source, event.companyId(), event.date(), concept, List.of(
                new Line(PostingRole.RECEIVABLE, event.total(), !refund),
                new Line(PostingRole.SALES_TAX, tax, refund),
                new Line(PostingRole.REVENUE, base, refund)));
    }
}
