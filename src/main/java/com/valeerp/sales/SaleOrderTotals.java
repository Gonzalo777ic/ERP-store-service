package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;

import java.util.ArrayList;
import java.util.List;

/** Recalcula las líneas de un pedido y devuelve sus totales; el impuesto va incluido en el precio. */
record SaleOrderTotals(Money subtotal, Money discount, Money globalDiscount, Money tax, Money base, Money total) {

    static SaleOrderTotals compute(String currency, List<SaleOrderLine> lines, Discount global) {
        Money zero = Money.zero(currency);
        if (lines.isEmpty()) {
            return new SaleOrderTotals(zero, zero, zero, zero, zero, zero);
        }
        Money subtotal = zero;
        Money lineDiscounts = zero;
        Money preGlobalNet = zero;
        List<Money> weights = new ArrayList<>(lines.size());
        for (SaleOrderLine line : lines) {
            line.recalculatePreGlobal();
            subtotal = subtotal.plus(line.grossMoney());
            lineDiscounts = lineDiscounts.plus(line.promotionAndLineDiscountMoney());
            Money weight = line.preGlobalNetMoney();
            weights.add(weight);
            preGlobalNet = preGlobalNet.plus(weight);
        }
        Money globalAmount = global.applyTo(preGlobalNet).cappedAt(preGlobalNet);
        List<Money> shares = MoneyAllocator.allocate(globalAmount, weights);

        Money tax = zero;
        Money base = zero;
        Money total = zero;
        Money appliedGlobal = zero;
        for (int i = 0; i < lines.size(); i++) {
            SaleOrderLine line = lines.get(i);
            line.applyGlobalShareAndTax(shares.get(i));
            tax = tax.plus(line.taxMoney());
            base = base.plus(Money.of(line.getBaseAmount(), currency));
            total = total.plus(line.totalMoney());
            appliedGlobal = appliedGlobal.plus(Money.of(line.getGlobalDiscountShare(), currency));
        }

        Money expectedNet = subtotal.minus(lineDiscounts).minus(appliedGlobal);
        if (expectedNet.compareTo(total) != 0) {
            throw new DomainException("Invariante de totales: total != bruto - descuentos");
        }
        if (base.plus(tax).compareTo(total) != 0) {
            throw new DomainException("Invariante de totales: total != base + impuesto");
        }
        return new SaleOrderTotals(subtotal, lineDiscounts.plus(appliedGlobal), appliedGlobal, tax, base, total);
    }
}
