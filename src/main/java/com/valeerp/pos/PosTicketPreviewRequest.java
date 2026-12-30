package com.valeerp.pos;

import java.util.List;

/**
 * Carrito a cotizar. El precio sale del catálogo y la tasa del catálogo fiscal.
 */
public record PosTicketPreviewRequest(
        Long posConfigId,
        List<Line> lines
) {
    public record Line(Long productId, int quantity, Long taxRateId) {
    }
}
