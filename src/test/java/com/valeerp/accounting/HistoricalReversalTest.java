package com.valeerp.accounting;

import com.valeerp.kernel.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoricalReversalTest {

    private static final String PEN = AccountingPolicy.DEFAULT_CURRENCY.code();

    private static JournalEntry posted(String reference) {
        Money amount = Money.of(new BigDecimal("10.00"), PEN);
        Money zero = Money.zero(PEN);
        JournalEntry entry = JournalEntry.draft(1L, 1L, LocalDate.of(2026, 1, 1), "Venta", reference, PEN);
        entry.addLine("12.1", "CxC", AccountClass.ASSET, amount, zero, null);
        entry.addLine("70.1", "Ventas", AccountClass.INCOME, zero, amount, null);
        entry.post(null, Instant.EPOCH);
        return entry;
    }

    @Test
    void importedReversalMarksTheOriginalAsReversed() {
        JournalEntry original = posted("SALE-1");
        JournalEntry reversal = posted("REV-SALE-1");
        reversal.markHistoricalReversal(original, Instant.EPOCH);
        assertEquals(JournalEntryStatus.REVERSED, original.getStatus());
        assertEquals(JournalEntryStatus.POSTED, reversal.getStatus());
    }

    @Test
    void classifiesLegacyCodesByPcgeElement() {
        assertEquals(AccountClass.ASSET, AccountingPolicy.classOfPcgeCode("10.4"));
        assertEquals(AccountClass.LIABILITY, AccountingPolicy.classOfPcgeCode("42.1"));
        assertEquals(AccountClass.EXPENSE, AccountingPolicy.classOfPcgeCode("63.1"));
    }
}
