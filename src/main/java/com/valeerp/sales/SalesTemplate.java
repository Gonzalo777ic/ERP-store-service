package com.valeerp.sales;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Plantilla de venta reutilizable. Los precios se toman del catálogo al aplicarla. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_templates")
public class SalesTemplate extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoicing_policy", nullable = false, length = 24)
    private InvoicingPolicy invoicingPolicy;

    @Column(length = 1000)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "global_discount_kind", length = 24)
    private DiscountKind globalDiscountKind;

    @Column(name = "global_discount_value", precision = 19, scale = 4)
    private BigDecimal globalDiscountValue;

    @ElementCollection
    @CollectionTable(name = "sales_template_lines", joinColumns = @JoinColumn(name = "template_id"))
    @OrderColumn(name = "line_order")
    private List<Line> lines = new ArrayList<>();

    protected SalesTemplate() {
    }

    static SalesTemplate from(String name, SaleOrder order, Instant now) {
        if (name == null || name.isBlank()) {
            throw new DomainException("El nombre de la plantilla es obligatorio");
        }
        if (order.getLines().isEmpty()) {
            throw new DomainException("Una plantilla exige al menos una línea");
        }
        SalesTemplate template = new SalesTemplate();
        template.name = name.trim();
        template.currency = order.getCurrency();
        template.invoicingPolicy = order.getInvoicingPolicy();
        template.notes = order.getNotes();
        template.globalDiscountKind = order.getGlobalDiscountKind();
        template.globalDiscountValue = order.getGlobalDiscountValue();
        order.getLines().forEach(line -> template.lines.add(new Line(line)));
        return template;
    }

    Discount globalDiscount() {
        return globalDiscountKind == null ? Discount.none() : Discount.of(globalDiscountKind, globalDiscountValue);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getCurrency() {
        return currency;
    }

    public InvoicingPolicy getInvoicingPolicy() {
        return invoicingPolicy;
    }

    public String getNotes() {
        return notes;
    }

    public List<Line> getLines() {
        return List.copyOf(lines);
    }

    @Embeddable
    public static class Line {
        @Column(name = "product_id", nullable = false)
        private Long productId;

        @Column(name = "product_name", nullable = false, length = 200)
        private String productName;

        @Column(nullable = false)
        private int quantity;

        @Column(name = "promotion_id")
        private Long promotionId;

        @Enumerated(EnumType.STRING)
        @Column(name = "discount_kind", length = 24)
        private DiscountKind discountKind;

        @Column(name = "discount_value", precision = 19, scale = 4)
        private BigDecimal discountValue;

        @Column(name = "tax_rate_id")
        private Long taxRateId;

        protected Line() {
        }

        Line(SaleOrderLine source) {
            this.productId = source.getProductId();
            this.productName = source.getProductName();
            this.quantity = source.getQuantity();
            this.promotionId = source.getPromotionId();
            this.discountKind = source.getExplicitDiscountKind();
            this.discountValue = source.getExplicitDiscountValue();
            this.taxRateId = source.getTaxRateId();
        }

        SaleOrderLineFactory.LineSpec toSpec() {
            Discount discount = discountKind == null ? Discount.none() : Discount.of(discountKind, discountValue);
            return new SaleOrderLineFactory.LineSpec(productId, quantity, promotionId, discount, taxRateId);
        }

        public Long getProductId() {
            return productId;
        }

        public String getProductName() {
            return productName;
        }

        public int getQuantity() {
            return quantity;
        }
    }
}
