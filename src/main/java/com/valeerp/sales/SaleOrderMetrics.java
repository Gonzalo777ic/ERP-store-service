package com.valeerp.sales;

import com.valeerp.kernel.Money;

import java.math.BigDecimal;

/** Indicadores derivados de un pedido: margen estimado y descuento manual. */
public final class SaleOrderMetrics {

    private SaleOrderMetrics() {
    }

    public static Money lineMargin(SaleOrderLine line, String currency) {
        if (line.getUnitCost() == null) {
            return null;
        }
        Money cost = Money.of(line.getUnitCost(), currency).times(line.getQuantity());
        return Money.of(line.getBaseAmount(), currency).minus(cost);
    }

    public static Money orderMargin(SaleOrder order) {
        if (order.getLines().isEmpty()) {
            return null;
        }
        Money total = Money.zero(order.getCurrency());
        for (SaleOrderLine line : order.getLines()) {
            Money margin = lineMargin(line, order.getCurrency());
            if (margin == null) {
                return null;
            }
            total = total.plus(margin);
        }
        return total;
    }

    public static BigDecimal percentOf(Money part, BigDecimal whole) {
        if (part == null || whole == null || whole.signum() == 0) {
            return null;
        }
        return part.amount().multiply(SalesPolicy.PERCENT_BASE).divide(whole, Money.SCALE, Money.ROUNDING);
    }

    /** Mayor porcentaje de descuento manual (línea + global) aplicado sobre el importe tras promoción. */
    public static BigDecimal manualDiscountPercent(SaleOrder order) {
        BigDecimal highest = BigDecimal.ZERO;
        for (SaleOrderLine line : order.getLines()) {
            Money gross = line.grossMoney();
            Money promotion = LinePromotionCalculator.discountOf(line.unitPriceMoney(), line.getQuantity(),
                    line.promotionSpec()).cappedAt(gross);
            Money afterPromotion = gross.minus(promotion);
            if (!afterPromotion.isPositive()) {
                continue;
            }
            Money manual = line.discountMoney().minus(promotion);
            BigDecimal percent = percentOf(manual, afterPromotion.amount());
            if (percent.compareTo(highest) > 0) {
                highest = percent;
            }
        }
        return highest;
    }
}
