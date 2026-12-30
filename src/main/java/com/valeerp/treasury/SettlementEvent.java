package com.valeerp.treasury;

import com.valeerp.kernel.Money;

import java.time.LocalDate;

/** Hecho publicado cuando se confirma o se revierte un cobro o un pago. */
public record SettlementEvent(Direction direction, Source source, Long documentId, Long companyId,
                              LocalDate date, Money amount, Long paymentMethodId, String concept,
                              boolean reversed) {

    public enum Direction { COLLECTION, PAYMENT }

    public enum Source {
        COLLECTION("AR-"),
        PAYABLE("AP-"),
        MASS_PAYMENT("MASS-"),
        ADVANCE("ADV-"),
        RECONCILIATION("REC-"),
        POS("POS-"),
        POS_REFUND("POS-RET-"),
        VENDOR_BILL("VB-");

        private final String prefix;

        Source(String prefix) {
            this.prefix = prefix;
        }

        public String key(Long documentId) {
            return prefix + documentId;
        }
    }

    public static SettlementEvent collection(Source source, Long documentId, Long companyId, LocalDate date,
                                             Money amount, Long paymentMethodId, String concept) {
        return new SettlementEvent(Direction.COLLECTION, source, documentId, companyId, date, amount,
                paymentMethodId, concept, false);
    }

    public static SettlementEvent payment(Source source, Long documentId, Long companyId, LocalDate date,
                                          Money amount, Long paymentMethodId, String concept) {
        return new SettlementEvent(Direction.PAYMENT, source, documentId, companyId, date, amount,
                paymentMethodId, concept, false);
    }

    public static SettlementEvent reversal(Direction direction, Source source, Long documentId, Long companyId) {
        return new SettlementEvent(direction, source, documentId, companyId, null, null, null, null, true);
    }
}
