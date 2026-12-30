package com.valeerp.sales;

import java.time.Instant;

public record SaleOrderCreateRequest(
        Long partnerId,
        Long opportunityId,
        String currency,
        Instant validUntil,
        String invoicingPolicy,
        String notes,
        Long branchId,
        Long warehouseId
) {
    public SaleOrderCreateRequest(Long partnerId, Long opportunityId, String currency, Instant validUntil,
                                  String invoicingPolicy, String notes) {
        this(partnerId, opportunityId, currency, validUntil, invoicingPolicy, notes, null, null);
    }

}
