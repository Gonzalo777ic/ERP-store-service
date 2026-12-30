package com.valeerp.reports;

import com.valeerp.kernel.AgingBucket;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {

    private ReportDtos() {
    }

    public record ReportMoney(BigDecimal amount, String currency) {
        public static ReportMoney of(Money money) {
            return new ReportMoney(money.amount(), money.currency());
        }
    }

    public record ReportsHubSummary(
            Instant asOf,
            ReportMoney salesMonthTotal,
            int salesOrderCount,
            int stockSkuBelowMin,
            int stockOnHandUnits,
            ReportMoney arOpenBalance,
            int arOverdueCount
    ) {
    }

    public record SalesKpiPoint(
            String period,
            String label,
            int orderCount,
            ReportMoney netSales,
            ReportMoney returns
    ) {
    }

    public record TopProduct(String productSku, String productName, int units, ReportMoney netSales) {
    }

    public record SalesKpiReport(
            Instant asOf,
            String periodLabel,
            ReportMoney totalNetSales,
            int totalOrders,
            ReportMoney avgTicket,
            BigDecimal returnRatePct,
            List<SalesKpiPoint> series,
            List<TopProduct> topProducts
    ) {
    }

    public record StockKpiRow(
            String productSku,
            String productName,
            String warehouseCode,
            int onHandQty,
            int reservedQty,
            int availableQty,
            int minQty,
            boolean belowMin,
            String uom
    ) {
    }

    public record StockKpiReport(
            Instant asOf,
            int totalSkus,
            int belowMinCount,
            int totalOnHandUnits,
            int totalReservedUnits,
            List<StockKpiRow> rows
    ) {
    }

    public record ArAgingBucket(AgingBucket key, String label, int documentCount, ReportMoney balance) {
    }

    public record ArKpiDocument(
            Long id,
            String documentNumber,
            String partnerName,
            LocalDate dueDate,
            ReportMoney balance,
            long daysOverdue,
            ReceivableReportStatus status
    ) {
    }

    public record ArKpiReport(
            Instant asOf,
            ReportMoney openBalance,
            ReportMoney overdueBalance,
            int openDocumentCount,
            int overdueDocumentCount,
            List<ArAgingBucket> aging,
            List<ArKpiDocument> documents
    ) {
    }
}
