package com.valeerp.sales;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Entrega parcial o total de un pedido confirmado. Registro inmutable. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sale_order_deliveries", indexes = @Index(name = "idx_sale_order_deliveries_order", columnList = "sale_order_id"))
public class SaleOrderDelivery extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sale_order_id", nullable = false)
    private Long saleOrderId;

    @Column(name = "delivered_at", nullable = false)
    private Instant deliveredAt;

    @Column(name = "delivered_by", nullable = false, length = 120)
    private String deliveredBy;

    @Column(length = 400)
    private String notes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "sale_order_delivery_lines", joinColumns = @JoinColumn(name = "delivery_id"))
    private List<Line> lines = new ArrayList<>();

    protected SaleOrderDelivery() {
    }

    static SaleOrderDelivery record(Long saleOrderId, Instant deliveredAt, String deliveredBy,
                                    String notes, List<Line> lines) {
        SaleOrderDelivery delivery = new SaleOrderDelivery();
        delivery.saleOrderId = saleOrderId;
        delivery.deliveredAt = deliveredAt;
        delivery.deliveredBy = deliveredBy;
        delivery.notes = notes == null || notes.isBlank() ? null : notes.trim();
        delivery.lines.addAll(lines);
        return delivery;
    }

    public Long getId() {
        return id;
    }

    public Instant getDeliveredAt() {
        return deliveredAt;
    }

    public String getDeliveredBy() {
        return deliveredBy;
    }

    public String getNotes() {
        return notes;
    }

    public List<Line> getLines() {
        return List.copyOf(lines);
    }

    @Embeddable
    public static class Line {
        @Column(name = "sale_order_line_id", nullable = false)
        private Long saleOrderLineId;

        @Column(name = "product_name", nullable = false, length = 200)
        private String productName;

        @Column(nullable = false)
        private int quantity;

        protected Line() {
        }

        Line(Long saleOrderLineId, String productName, int quantity) {
            this.saleOrderLineId = saleOrderLineId;
            this.productName = productName;
            this.quantity = quantity;
        }

        public Long getSaleOrderLineId() {
            return saleOrderLineId;
        }

        public String getProductName() {
            return productName;
        }

        public int getQuantity() {
            return quantity;
        }
    }
}
