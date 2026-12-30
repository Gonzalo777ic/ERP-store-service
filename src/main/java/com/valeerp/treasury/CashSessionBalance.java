package com.valeerp.treasury;

import com.valeerp.kernel.Money;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementStatus;
import com.valeerp.store.service.model.CashMovementType;

import java.util.List;

/**
 * Saldo de una sesión de caja calculado sobre su libro.
 * Solo los movimientos en efectivo alteran el esperado; los demás métodos se informan aparte.
 * Los pares anulados (original + compensación) no inflan ingresos ni egresos.
 */
public record CashSessionBalance(Money income, Money expense, Money expectedCash, Money nonCashNet) {

    public static CashSessionBalance of(CashSession session, List<CashMovement> movements) {
        String currency = session.getCurrencyCode();
        Money income = Money.zero(currency);
        Money expense = Money.zero(currency);
        Money nonCash = Money.zero(currency);
        Money expected = session.openingCash();
        for (CashMovement movement : movements) {
            if (movement.getChannel() != CashChannel.CASH_REGISTER) {
                continue;
            }
            Money effect = movement.signedEffectOnCash();
            if (!movement.affectsPhysicalCash()) {
                nonCash = nonCash.plus(effect);
                continue;
            }
            expected = expected.plus(effect);
            if (!countsInTotals(movement)) {
                continue;
            }
            if (effect.isPositive()) {
                income = income.plus(effect);
            } else if (effect.isNegative()) {
                expense = expense.minus(effect);
            }
        }
        return new CashSessionBalance(income, expense, expected, nonCash);
    }

    private static boolean countsInTotals(CashMovement movement) {
        return movement.getStatus() == CashMovementStatus.PROCESSED
                && movement.getType() != CashMovementType.COMPENSATION
                && !TreasuryPolicy.SOURCE_SESSION_CLOSE.equals(movement.getSourceDocumentType());
    }
}
