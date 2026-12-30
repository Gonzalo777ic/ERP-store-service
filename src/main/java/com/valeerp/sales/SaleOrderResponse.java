package com.valeerp.sales;

import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SaleOrderResponse(
        Long id,
        Long partnerId,
        Long opportunityId,
        String status,
        String invoicingPolicy,
        String currency,
        Instant validUntil,
        BigDecimal subtotalAmount,
        BigDecimal discountAmount,
        BigDecimal globalDiscountAmount,
        BigDecimal baseAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        String globalDiscountKind,
        BigDecimal globalDiscountValue,
        Long sellerId,
        Long salesTeamId,
        Long territoryId,
        Long commissionRuleId,
        String notes,
        Instant createdAt,
        Instant confirmedAt,
        Instant cancelledAt,
        List<SaleOrderLineResponse> lines,
        SaleOrderDocumentResponse commercialDocument,
        Instant expiredAt,
        BigDecimal marginAmount,
        BigDecimal marginPercent,
        BigDecimal manualDiscountPercent,
        Long saleId,
        Long branchId,
        Long warehouseId
) {

    public static SaleOrderResponse from(SaleOrder order) {
        Money margin = SaleOrderMetrics.orderMargin(order);
        return new SaleOrderResponse(
                order.getId(),
                order.getPartnerId(),
                order.getOpportunityId(),
                order.isExpired() ? SalesPolicy.EXPIRED_STATUS : order.getStatus().name(),
                order.getInvoicingPolicy().name(),
                order.getCurrency(),
                order.getValidUntil(),
                order.getSubtotalAmount(),
                order.getDiscountAmount(),
                order.getGlobalDiscountAmount(),
                order.getBaseAmount(),
                order.getTaxAmount(),
                order.getTotalAmount(),
                order.getGlobalDiscountKind() == null ? null : order.getGlobalDiscountKind().name(),
                order.getGlobalDiscountValue(),
                order.getSellerId(),
                order.getSalesTeamId(),
                order.getTerritoryId(),
                order.getCommissionRuleId(),
                order.getNotes(),
                order.getCreatedAt(),
                order.getConfirmedAt(),
                order.getCancelledAt(),
                order.getLines().stream().map(line -> SaleOrderLineResponse.from(line, order.getCurrency())).toList(),
                SaleOrderDocumentResponse.from(order.getCommercialDocument()),
                order.getExpiredAt(),
                margin == null ? null : margin.amount(),
                SaleOrderMetrics.percentOf(margin, order.getBaseAmount()),
                SaleOrderMetrics.manualDiscountPercent(order),
                order.getSaleId(),
                order.getBranchId(),
                order.getWarehouseId()
        );
    }
}
