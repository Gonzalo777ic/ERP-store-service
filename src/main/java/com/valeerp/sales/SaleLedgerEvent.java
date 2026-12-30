package com.valeerp.sales;

import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Hecho contable de tickets POS y devoluciones de venta. */
public record SaleLedgerEvent(Source source, Long documentId, Long companyId, LocalDate date,
                              Money total, Money tax, boolean reversed) {

    public enum Source {
        POS("POS-", false),
        POS_RETURN("POS-RET-", true),
        RETURN("RET-", true);

        private final String prefix;
        private final boolean refund;

        Source(String prefix, boolean refund) {
            this.prefix = prefix;
            this.refund = refund;
        }

        public String key(Long documentId) {
            return prefix + documentId;
        }

        public boolean refund() {
            return refund;
        }
    }

    public static SaleLedgerEvent posted(Source source, Long documentId, Long companyId, LocalDate date,
                                         Money total, Money tax) {
        return new SaleLedgerEvent(source, documentId, companyId, date, total, tax, false);
    }

    public static SaleLedgerEvent reversal(Source source, Long documentId, Long companyId) {
        return new SaleLedgerEvent(source, documentId, companyId, null, null, null, true);
    }

    /** Impuesto proporcional de una devolución respecto del documento original. */
    public static Money proportionalTax(Money refund, BigDecimal originalTotal, BigDecimal originalTax) {
        if (originalTotal == null || originalTax == null || originalTotal.signum() <= 0 || originalTax.signum() <= 0) {
            return Money.zero(refund.currency());
        }
        return Money.of(refund.amount().multiply(originalTax)
                .divide(originalTotal, Money.SCALE, Money.ROUNDING), refund.currency()).cappedAt(refund);
    }
}
