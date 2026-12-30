package com.valeerp.accounting;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

/**
 * Política local de contabilidad. Códigos de diario por defecto y moneda viven aquí.
 */
public final class AccountingPolicy {

    public static final Currency DEFAULT_CURRENCY = Currency.PEN;

    public static final int DEFAULT_PAGE_SIZE = 20;

    public static final int ACCOUNT_CODE_MAX_LENGTH = 32;
    public static final int ACCOUNT_NAME_MAX_LENGTH = 200;
    public static final int JOURNAL_CODE_MAX_LENGTH = 16;
    public static final int JOURNAL_NAME_MAX_LENGTH = 120;
    public static final int CODE_MAX_LENGTH = 32;
    public static final int NAME_MAX_LENGTH = 120;
    public static final int CONCEPT_MAX_LENGTH = 240;
    /** Deja espacio para el prefijo de reverso dentro de la columna de 80. */
    public static final int REFERENCE_MAX_LENGTH = 76;

    public static final String SALES_JOURNAL_CODE = "VEN";
    public static final String SALES_JOURNAL_NAME = "Diario de ventas";
    public static final String MISC_JOURNAL_CODE = "GEN";
    public static final String MISC_JOURNAL_NAME = "Diario general";
    public static final String PURCHASES_JOURNAL_CODE = "COM";
    public static final String PURCHASES_JOURNAL_NAME = "Diario de compras";
    public static final String BANK_JOURNAL_CODE = "BCO";
    public static final String BANK_JOURNAL_NAME = "Diario de bancos";
    public static final String CASH_JOURNAL_CODE = "CAJ";
    public static final String CASH_JOURNAL_NAME = "Diario de caja";
    public static final String SALE_REFERENCE_PREFIX = "SALE-";
    public static final String REVERSAL_REFERENCE_PREFIX = "REV-";
    public static final String DEPRECIATION_REFERENCE_PREFIX = "DEP-";
    public static final String RECURRING_REFERENCE_PREFIX = "REC-";

    public static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final int PERCENT_SCALE = 2;
    public static final int MAX_USEFUL_LIFE_MONTHS = 1200;

    private AccountingPolicy() {
    }

    public static String currency() {
        return DEFAULT_CURRENCY.code();
    }

    public static Money money(BigDecimal amount) {
        return Money.of(amount == null ? BigDecimal.ZERO : amount, currency());
    }

    public static Money zero() {
        return Money.zero(currency());
    }

    public static LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, ZoneId.systemDefault());
    }

    public static Long requireCompany(Long companyId) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        CompanyContext.ensureActive(companyId);
        return companyId;
    }

    public static String requireText(String value, int max, String label) {
        if (value == null || value.isBlank()) {
            throw new DomainException(label + " es obligatorio");
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new DomainException(label + " excede " + max + " caracteres");
        }
        return trimmed;
    }

    public static String requireCode(String value, String label) {
        return requireText(value, CODE_MAX_LENGTH, label).toUpperCase(Locale.ROOT);
    }

    public static LocalDate requireDate(LocalDate value, String label) {
        if (value == null) {
            throw new DomainException(label + " es obligatoria");
        }
        return value;
    }

    /** Porcentaje de {@code part} sobre {@code whole}; nulo si la base es cero. */
    public static BigDecimal percentOf(Money part, Money whole) {
        if (whole.isZero()) {
            return null;
        }
        return part.amount().multiply(HUNDRED).divide(whole.amount().abs(), PERCENT_SCALE, Money.ROUNDING);
    }

    /** Saldo en el sentido natural de la clase de cuenta. */
    public static Money naturalBalance(AccountClass accountClass, Money debit, Money credit) {
        return switch (accountClass) {
            case LIABILITY, EQUITY, INCOME -> credit.minus(debit);
            case ASSET, EXPENSE, OFF_BALANCE -> debit.minus(credit);
        };
    }

    public static boolean isResult(AccountClass accountClass) {
        return accountClass == AccountClass.INCOME || accountClass == AccountClass.EXPENSE;
    }

    /** Clasifica una cuenta por el elemento PCGE de su código. */
    public static AccountClass classOfPcgeCode(String code) {
        char element = code == null || code.isEmpty() ? '0' : code.charAt(0);
        return switch (element) {
            case '1', '2', '3' -> AccountClass.ASSET;
            case '4' -> AccountClass.LIABILITY;
            case '5' -> AccountClass.EQUITY;
            case '6', '8', '9' -> AccountClass.EXPENSE;
            case '7' -> AccountClass.INCOME;
            default -> AccountClass.OFF_BALANCE;
        };
    }
}
