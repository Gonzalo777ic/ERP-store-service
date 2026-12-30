package com.valeerp.pos;

import java.util.List;

/**
 * Cobro atómico de un carrito: abre, agrega líneas, registra pagos y publica en una transacción.
 */
public record PosTicketCheckoutRequest(
        Long posConfigId,
        Long cashSessionId,
        Long partnerId,
        List<PosTicketPreviewRequest.Line> lines,
        List<PosTicketAddPaymentRequest> payments
) {
}
