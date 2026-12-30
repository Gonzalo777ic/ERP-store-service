package com.valeerp.reports;

import com.valeerp.kernel.Currency;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

/** Parámetros de los reportes del ERP. */
public final class ReportPolicy {

    public static final Currency CURRENCY = Currency.PEN;

    public static final int SALES_WINDOW_MONTHS = 6;
    public static final int TOP_PRODUCTS_LIMIT = 10;
    public static final int PERCENT_SCALE = 1;
    public static final BigDecimal PERCENT_FACTOR = BigDecimal.valueOf(100);

    public static final Locale LOCALE = Locale.forLanguageTag("es-PE");

    public static final String UNKNOWN_PRODUCT_PREFIX = "Producto #";

    private ReportPolicy() {
    }

    public static Money money(BigDecimal amount) {
        return Money.of(amount == null ? BigDecimal.ZERO : amount, CURRENCY.code());
    }

    public static Money zero() {
        return Money.zero(CURRENCY.code());
    }

    /** Las ventas se guardan en la hora local del servidor. */
    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }

    public static Money average(Money total, int count) {
        if (count <= 0) {
            return zero();
        }
        return money(total.amount().divide(BigDecimal.valueOf(count), Money.SCALE, Money.ROUNDING));
    }

    public static BigDecimal percent(Money part, Money whole) {
        if (!whole.isPositive()) {
            return BigDecimal.ZERO.setScale(PERCENT_SCALE);
        }
        return part.amount().multiply(PERCENT_FACTOR)
                .divide(whole.amount(), PERCENT_SCALE, Money.ROUNDING);
    }
}
