package com.valeerp.sales;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Autorización registrada sobre un pedido. Cubre hasta el valor aprobado. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sale_order_approvals", indexes = @Index(name = "idx_sale_order_approvals_order", columnList = "sale_order_id"))
public class SaleOrderApproval extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_order_id", nullable = false)
    private Long saleOrderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private SaleApprovalKind kind;

    @Column(name = "approved_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal approvedValue;

    @Column(name = "approved_by", nullable = false, length = 120)
    private String approvedBy;

    @Column(name = "approved_at", nullable = false)
    private Instant approvedAt;

    @Column(nullable = false, length = 400)
    private String reason;

    protected SaleOrderApproval() {
    }

    public static SaleOrderApproval grant(Long saleOrderId, SaleApprovalKind kind, BigDecimal value,
                                          String approvedBy, Instant approvedAt, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("El motivo de la autorización es obligatorio");
        }
        SaleOrderApproval approval = new SaleOrderApproval();
        approval.saleOrderId = saleOrderId;
        approval.kind = kind;
        approval.approvedValue = value;
        approval.approvedBy = approvedBy;
        approval.approvedAt = approvedAt;
        approval.reason = reason.trim();
        return approval;
    }

    public boolean covers(BigDecimal value) {
        return value.compareTo(approvedValue) <= 0;
    }

    public Long getId() {
        return id;
    }

    public Long getSaleOrderId() {
        return saleOrderId;
    }

    public SaleApprovalKind getKind() {
        return kind;
    }

    public BigDecimal getApprovedValue() {
        return approvedValue;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public String getReason() {
        return reason;
    }
}
