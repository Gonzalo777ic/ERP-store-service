package com.valeerp.accounting.costcenter;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;

@Embeddable
public class AllocationShare {

    @Column(name = "cost_center_id", nullable = false)
    private Long costCenterId;

    @Column(name = "share_percent", nullable = false, precision = 5, scale = AccountingPolicy.PERCENT_SCALE)
    private BigDecimal percent;

    protected AllocationShare() {
    }

    public static AllocationShare of(Long costCenterId, BigDecimal percent) {
        if (costCenterId == null) {
            throw new DomainException("El centro de costo es obligatorio");
        }
        if (percent == null || percent.signum() <= 0 || percent.compareTo(AccountingPolicy.HUNDRED) > 0) {
            throw new DomainException("El porcentaje debe estar entre 0 y 100");
        }
        AllocationShare share = new AllocationShare();
        share.costCenterId = costCenterId;
        share.percent = percent.setScale(AccountingPolicy.PERCENT_SCALE, Money.ROUNDING);
        if (share.percent.signum() == 0) {
            throw new DomainException("El porcentaje debe ser mayor que cero");
        }
        return share;
    }

    public Long costCenterId() {
        return costCenterId;
    }

    public BigDecimal percent() {
        return percent;
    }
}
