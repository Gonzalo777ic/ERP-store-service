package com.valeerp.accounting.overview;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.kernel.Money;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/** Convenciones de las vistas de lectura de contabilidad. */
public final class AccountingOverviewPolicy {

    public static final String ENTRY_PREFIX = "AS-";
    public static final String PAYABLE_PREFIX = "CXP-";
    public static final String SALE_PREFIX = "VENTA-";
    public static final String UNKNOWN_PARTNER_PREFIX = "Partner #";
    public static final String UNKNOWN_COMPANY_PREFIX = "Compañía #";

    public static final String UNTAXED_LINE = "Base imponible";
    public static final String TAX_LINE = "Impuesto";

    private AccountingOverviewPolicy() {
    }

    public static String currency() {
        return AccountingPolicy.DEFAULT_CURRENCY.code();
    }

    public static Money zero() {
        return Money.zero(currency());
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZoneId.systemDefault()));
    }
}
