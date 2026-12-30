package com.valeerp.outbox;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Hecho de inventario que contabilidad convierte en asiento. */
public record AccountingEvent(
        Long documentId,
        Long relatedDocumentId,
        String documentNumber,
        Long companyId,
        LocalDate date,
        String currency,
        BigDecimal untaxed,
        BigDecimal tax,
        BigDecimal total,
        String source,
        Long paymentMethodId
) {
}
