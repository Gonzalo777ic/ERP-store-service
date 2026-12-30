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

import java.time.Instant;

/** Reclamo de garantía vinculado a una línea del pedido original. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_warranty_claims", indexes = @Index(name = "idx_warranty_claims_line", columnList = "sale_order_line_id"))
public class WarrantyClaim extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_order_id", nullable = false)
    private Long saleOrderId;

    @Column(name = "sale_order_line_id", nullable = false)
    private Long saleOrderLineId;

    @Column(name = "partner_id", nullable = false)
    private Long partnerId;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "product_name", nullable = false, length = 200)
    private String productName;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, length = 1000)
    private String issue;

    @Column(name = "coverage_until", nullable = false)
    private Instant coverageUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private WarrantyClaimStatus status;

    @Column(length = 1000)
    private String resolution;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WarrantyClaim() {
    }

    static WarrantyClaim open(SaleOrder order, SaleOrderLine line, Integer quantity, String issue,
                              Instant coverageUntil, Instant now) {
        if (!order.getStatus().isConfirmed()) {
            throw new DomainException("Solo un pedido confirmado admite reclamos de garantía");
        }
        if (now.isAfter(coverageUntil)) {
            throw new DomainException("La garantía de este producto ya venció");
        }
        if (quantity == null || quantity <= 0 || quantity > line.getQuantity()) {
            throw new DomainException("La cantidad reclamada no es válida");
        }
        WarrantyClaim claim = new WarrantyClaim();
        claim.saleOrderId = order.getId();
        claim.saleOrderLineId = line.getId();
        claim.partnerId = order.getPartnerId();
        claim.productId = line.getProductId();
        claim.productName = line.getProductName();
        claim.quantity = quantity;
        claim.issue = requireText(issue, "La descripción del problema es obligatoria");
        claim.coverageUntil = coverageUntil;
        claim.status = WarrantyClaimStatus.OPEN;
        claim.createdAt = now;
        claim.updatedAt = now;
        return claim;
    }

    void approve(String notes, Instant now) {
        transition(WarrantyClaimStatus.OPEN, WarrantyClaimStatus.APPROVED, notes, now);
    }

    void reject(String notes, Instant now) {
        transition(WarrantyClaimStatus.OPEN, WarrantyClaimStatus.REJECTED, notes, now);
    }

    void resolve(String notes, Instant now) {
        transition(WarrantyClaimStatus.APPROVED, WarrantyClaimStatus.RESOLVED, notes, now);
    }

    private void transition(WarrantyClaimStatus from, WarrantyClaimStatus to, String notes, Instant now) {
        if (status != from) {
            throw new DomainException("El reclamo no admite esta acción en estado " + status.name());
        }
        this.resolution = requireText(notes, "La observación es obligatoria");
        this.status = to;
        this.updatedAt = now;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainException(message);
        }
        return value.trim();
    }

    public Long getId() { return id; }
    public Long getSaleOrderId() { return saleOrderId; }
    public Long getSaleOrderLineId() { return saleOrderLineId; }
    public Long getPartnerId() { return partnerId; }
    public Long getProductId() { return productId; }
    public String getProductName() { return productName; }
    public int getQuantity() { return quantity; }
    public String getIssue() { return issue; }
    public Instant getCoverageUntil() { return coverageUntil; }
    public WarrantyClaimStatus getStatus() { return status; }
    public String getResolution() { return resolution; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
