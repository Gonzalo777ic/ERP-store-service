package com.valeerp.sales;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;

/** Descuento manual máximo que un rol puede conceder sin aprobación. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_role_discount_limits")
public class RoleDiscountLimit extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String role;

    @Column(name = "max_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal maxPercent;

    @Column(name = "updated_by", nullable = false, length = 120)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RoleDiscountLimit() {
    }

    public static RoleDiscountLimit of(String role, BigDecimal maxPercent, String actor, Instant now) {
        if (role == null || !SalesPolicy.SALES_ROLES.contains(role)) {
            throw new DomainException("Rol de ventas no soportado: " + role);
        }
        RoleDiscountLimit limit = new RoleDiscountLimit();
        limit.role = role;
        limit.change(maxPercent, actor, now);
        return limit;
    }

    public void change(BigDecimal maxPercent, String actor, Instant now) {
        if (maxPercent == null || maxPercent.signum() < 0 || maxPercent.compareTo(SalesPolicy.PERCENT_BASE) > 0) {
            throw new DomainException("El descuento máximo debe estar entre 0 y 100");
        }
        this.maxPercent = maxPercent.setScale(Money.SCALE, Money.ROUNDING);
        this.updatedBy = actor;
        this.updatedAt = now;
    }

    @Override
    public Long getId() {
        return id;
    }

    public String getRole() {
        return role;
    }

    public BigDecimal getMaxPercent() {
        return maxPercent;
    }
}
