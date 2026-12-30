package com.valeerp.store.service.model;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import com.valeerp.kernel.Money;
import com.valeerp.sales.PricedLine;
import com.valeerp.sales.RegisterSale;
import lombok.Getter;

import java.math.BigDecimal;

@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sale_details")
@Getter
public class SaleDetail extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    @JsonIgnore
    private Sale sale;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    /** Neto de línea tras descuentos; nunca el subtotal enviado por el cliente. */
    @Column(name = "subtotal", nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "line_discount", nullable = false, precision = 19, scale = 2)
    private BigDecimal lineDiscount = BigDecimal.ZERO;

    @Column(name = "global_discount_share", nullable = false, precision = 19, scale = 2)
    private BigDecimal globalDiscountShare = BigDecimal.ZERO;

    @Column(name = "tax_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(name = "base_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal baseAmount = BigDecimal.ZERO;

    @Column(name = "tax_rate_id", nullable = false)
    private Long taxRateId;

    @Column(name = "promotion_id")
    private Long promotionId;

    protected SaleDetail() {
    }

    static SaleDetail of(Sale sale, RegisterSale.Line line, PricedLine priced) {
        SaleDetail detail = new SaleDetail();
        detail.sale = sale;
        detail.productId = line.productId();
        detail.quantity = line.quantity();
        detail.unitPrice = priced.gross().amount()
                .divide(BigDecimal.valueOf(line.quantity()), Money.SCALE, Money.ROUNDING);
        detail.subtotal = priced.net().amount();
        detail.lineDiscount = priced.promotionDiscount().plus(priced.lineDiscount()).amount();
        detail.globalDiscountShare = priced.globalDiscountShare().amount();
        detail.taxAmount = priced.tax().amount();
        detail.baseAmount = priced.base().amount();
        detail.taxRateId = line.taxRateId();
        detail.promotionId = line.promotionId();
        return detail;
    }
}
