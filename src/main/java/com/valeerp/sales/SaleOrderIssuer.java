package com.valeerp.sales;

import java.time.LocalDateTime;
import java.util.List;

/** Emite la venta de un pedido confirmado con los importes que el pedido ya fijó. */
public interface SaleOrderIssuer {

    Long issue(OrderSale sale);

    record OrderSale(Long partnerId, boolean business, int creditDays, Long sellerId, LocalDateTime saleDate,
                     Long salesTeamId, Long territoryId, Long commissionRuleId,
                     Long branchId, Long warehouseId,
                     List<RegisterSale.Line> lines, SaleTotals totals) {
    }
}
