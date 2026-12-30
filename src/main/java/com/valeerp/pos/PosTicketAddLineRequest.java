package com.valeerp.pos;

import java.math.BigDecimal;

/**
 * El nombre y el precio unitario se toman del catálogo; productName y unitPrice del cliente se ignoran.
 */
public record PosTicketAddLineRequest(
        Long productId,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        Long taxRateId
) {
}
