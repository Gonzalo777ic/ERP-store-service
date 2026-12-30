package com.valeerp.sales;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Meta de venta de un vendedor en un periodo. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_targets")
public class SalesTarget extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "seller_id", nullable = false)
    private Long sellerId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false)
    private LocalDate periodEnd;

    @Column(name = "target_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal targetAmount;

    @Column(nullable = false, length = 3)
    private String currency;

    protected SalesTarget() {
    }

    static SalesTarget define(Long sellerId, LocalDate start, LocalDate end, Money target) {
        SalesTarget salesTarget = new SalesTarget();
        salesTarget.change(sellerId, start, end, target);
        return salesTarget;
    }

    void change(Long sellerId, LocalDate start, LocalDate end, Money target) {
        if (sellerId == null) {
            throw new DomainException("El vendedor es obligatorio");
        }
        if (start == null || end == null || end.isBefore(start)) {
            throw new DomainException("El periodo de la meta no es válido");
        }
        if (target == null || !target.isPositive()) {
            throw new DomainException("La meta debe ser mayor que cero");
        }
        this.sellerId = sellerId;
        this.periodStart = start;
        this.periodEnd = end;
        this.targetAmount = target.amount();
        this.currency = target.currency();
    }

    public Long getId() {
        return id;
    }

    public Long getSellerId() {
        return sellerId;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public Money target() {
        return Money.of(targetAmount, currency);
    }
}
