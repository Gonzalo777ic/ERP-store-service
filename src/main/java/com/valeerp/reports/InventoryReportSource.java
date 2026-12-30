package com.valeerp.reports;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface InventoryReportSource {

    record StockPosition(
            Long productId,
            String productSku,
            String productName,
            Long warehouseId,
            String warehouseCode,
            int onHandQty,
            int reservedQty,
            int availableQty,
            int minQty,
            boolean belowMin,
            String uom
    ) {
    }

    record StockSnapshot(Instant asOf, List<StockPosition> rows) {
    }

    record ProductReference(Long id, String sku, String name) {
    }

    StockSnapshot stockSnapshot();

    Map<Long, ProductReference> productReferences(Collection<Long> productIds);
}
