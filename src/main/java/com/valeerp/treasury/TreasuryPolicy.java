package com.valeerp.treasury;

import com.valeerp.kernel.Currency;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Política local de Caja / Tesorería. Moneda y límites viven aquí, no en controladores.
 */
public final class TreasuryPolicy {

    public static final Currency DEFAULT_CURRENCY = Currency.PEN;

    public static final int DEFAULT_PAGE_SIZE = 20;

    public static final int CODE_MAX_LENGTH = 32;
    public static final int NAME_MAX_LENGTH = 120;
    public static final int CONCEPT_MAX_LENGTH = 400;
    public static final int REFERENCE_MAX_LENGTH = 120;
    public static final int DIFFERENCE_NOTE_MAX_LENGTH = 500;

    public static final String SOURCE_COLLECTION = "COLLECTION";
    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_SESSION_CLOSE = "CASH_SESSION_CLOSE";
    public static final String SOURCE_MASS_PAYMENT = "MASS_VENDOR_PAYMENT";
    public static final String SOURCE_CASH_BANK_TRANSFER = "CASH_BANK_TRANSFER";
    public static final String SOURCE_POS_TICKET = "POS_TICKET";
    public static final String SOURCE_POS_RETURN = "POS_RETURN";
    public static final String SOURCE_ADVANCE = "ADVANCE";
    public static final int AGING_THIRD_LIMIT_DAYS = 90;

    public static final int EXCHANGE_RATE_SCALE = 6;
    public static final int BANK_STATEMENT_MAX_LINES = 5000;
    public static final int RECONCILIATION_WINDOW_DAYS = 7;
    public static final int CASH_FLOW_DEFAULT_DAYS = 30;
    public static final int CASH_FLOW_MAX_DAYS = 366;
    public static final int CONVERSION_BATCH_MAX = 500;

    private TreasuryPolicy() {
    }

    public static String baseCurrency() {
        return DEFAULT_CURRENCY.code();
    }

    public static LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, ZoneId.systemDefault());
    }

    /** Los movimientos de POS y de transferencias caja-banco se revierten desde su documento. */
    public static boolean allowsManualVoid(String sourceDocumentType) {
        return !SOURCE_POS_TICKET.equals(sourceDocumentType)
                && !SOURCE_POS_RETURN.equals(sourceDocumentType)
                && !SOURCE_CASH_BANK_TRANSFER.equals(sourceDocumentType)
                && !SOURCE_ADVANCE.equals(sourceDocumentType)
                && !SOURCE_SESSION_CLOSE.equals(sourceDocumentType);
    }
}
