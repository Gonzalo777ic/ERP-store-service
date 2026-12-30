package com.valeerp.sales;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SaleApprovalDtos {

    private SaleApprovalDtos() {
    }

    public record ApprovalRequest(String kind, String reason) {
    }

    public record ApprovalView(Long id, String kind, BigDecimal approvedValue, String approvedBy,
                               Instant approvedAt, String reason) {
        static ApprovalView from(SaleOrderApproval approval) {
            return new ApprovalView(approval.getId(), approval.getKind().name(), approval.getApprovedValue(),
                    approval.getApprovedBy(), approval.getApprovedAt(), approval.getReason());
        }
    }

    public record CreditCheck(String currency, BigDecimal creditLimit, BigDecimal outstanding,
                              BigDecimal exposure, boolean exceeded, boolean approved) {
    }

    public record DiscountCheck(BigDecimal discountPercent, BigDecimal maxPercent,
                                boolean exceeded, boolean approved) {
    }

    public record ApprovalStatus(CreditCheck credit, DiscountCheck discount, boolean canApprove,
                                 List<ApprovalView> approvals) {
    }

    public record DiscountLimitView(String role, BigDecimal maxPercent) {
    }

    public record DiscountLimitRequest(BigDecimal maxPercent) {
    }
}
