package com.valeerp.reports;

import com.valeerp.reports.InventoryReportSource.StockPosition;
import com.valeerp.reports.InventoryReportSource.StockSnapshot;
import com.valeerp.reports.ReportDtos.StockKpiReport;
import com.valeerp.reports.ReportDtos.StockKpiRow;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class StockReportService {

    private final InventoryReportSource inventorySource;

    public StockReportService(InventoryReportSource inventorySource) {
        this.inventorySource = inventorySource;
    }

    public StockKpiReport report() {
        StockSnapshot snapshot = inventorySource.stockSnapshot();
        Set<Long> products = new HashSet<>();
        Set<Long> belowMin = new HashSet<>();
        int onHand = 0;
        int reserved = 0;
        List<StockKpiRow> rows = new ArrayList<>();
        for (StockPosition position : snapshot.rows()) {
            products.add(position.productId());
            if (position.belowMin()) {
                belowMin.add(position.productId());
            }
            onHand += position.onHandQty();
            reserved += position.reservedQty();
            rows.add(new StockKpiRow(
                    position.productSku(),
                    position.productName(),
                    position.warehouseCode(),
                    position.onHandQty(),
                    position.reservedQty(),
                    position.availableQty(),
                    position.minQty(),
                    position.belowMin(),
                    position.uom()
            ));
        }
        return new StockKpiReport(snapshot.asOf(), products.size(), belowMin.size(), onHand, reserved, rows);
    }
}
