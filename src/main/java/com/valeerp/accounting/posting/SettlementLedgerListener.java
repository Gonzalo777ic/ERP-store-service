package com.valeerp.accounting.posting;

import com.valeerp.accounting.posting.AutoPostingService.Line;
import com.valeerp.treasury.SettlementEvent;
import com.valeerp.treasury.SettlementEvent.Direction;
import com.valeerp.treasury.SettlementEvent.Source;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Contabiliza cobros y pagos dentro de la transacción del documento de origen. */
@Component
public class SettlementLedgerListener {

    private final AutoPostingService posting;
    private final PostingConfigService config;
    private final PaymentMethodAccountService methodAccounts;

    public SettlementLedgerListener(AutoPostingService posting, PostingConfigService config,
                                    PaymentMethodAccountService methodAccounts) {
        this.posting = posting;
        this.config = config;
        this.methodAccounts = methodAccounts;
    }

    @EventListener
    @Transactional
    public void onSettlement(SettlementEvent event) {
        PostingKind kind = event.direction() == Direction.COLLECTION ? PostingKind.COLLECTION : PostingKind.PAYMENT;
        String source = event.source().key(event.documentId());
        if (event.reversed()) {
            posting.reverse(kind, source, event.companyId());
            return;
        }
        PaymentMethodAccountService.Funds funds = methodAccounts.resolve(
                config.companyOrDefault(event.companyId()), event.paymentMethodId());
        boolean payment = event.direction() == Direction.PAYMENT;
        boolean outflow = payment || event.source() == Source.POS_REFUND;
        PostingRole counterpart = payment ? PostingRole.PAYABLE : PostingRole.RECEIVABLE;
        List<Line> lines = List.of(
                new Line(funds.role(), event.amount(), !outflow, funds.account()),
                new Line(counterpart, event.amount(), outflow));
        posting.post(kind, source, event.companyId(), event.date(), event.concept(), lines);
    }
}
