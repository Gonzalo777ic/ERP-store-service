package com.valeerp.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PaymentCandidateResponse(
        Long invoiceId,
        String documentNumber,
        LocalDate issueDate,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal residual,
        BigDecimal suggested,
        String currencyCode
) {
}
