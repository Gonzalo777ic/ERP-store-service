package com.valeerp.accounting;

import com.valeerp.accounting.asset.FixedAsset;
import com.valeerp.accounting.asset.FixedAssetStatus;
import com.valeerp.accounting.costcenter.AllocationRule;
import com.valeerp.accounting.costcenter.AllocationShare;
import com.valeerp.accounting.recurring.RecurrenceFrequency;
import com.valeerp.accounting.recurring.RecurringEntry;
import com.valeerp.accounting.recurring.RecurringLine;
import com.valeerp.accounting.recurring.RecurringStatus;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LedgerExtensionsTest {

    private static final LedgerAccount ASSET = LedgerAccount.of("33.1", "Equipos", AccountClass.ASSET);
    private static final LedgerAccount ACCUMULATED = LedgerAccount.of("39.1", "Depreciación", AccountClass.ASSET);
    private static final LedgerAccount EXPENSE = LedgerAccount.of("68.1", "Gasto", AccountClass.EXPENSE);

    private static Money money(String value) {
        return AccountingPolicy.money(new BigDecimal(value));
    }

    @Test
    void straightLineDepreciationAbsorbsRoundingInTheLastMonth() {
        FixedAsset asset = FixedAsset.register(1L, "AF-1", "Laptop", LocalDate.of(2026, 1, 15), null,
                money("100"), money("0"), 3, ASSET, ACCUMULATED, EXPENSE, null);
        assertEquals(money("33.33"), asset.nextCharge());
        asset.recordCharge(YearMonth.of(2026, 1), asset.nextCharge(), 1L);
        asset.recordCharge(YearMonth.of(2026, 2), asset.nextCharge(), 2L);
        assertEquals(money("33.34"), asset.nextCharge());
        asset.recordCharge(YearMonth.of(2026, 3), asset.nextCharge(), 3L);
        assertEquals(FixedAssetStatus.FULLY_DEPRECIATED, asset.getStatus());
        assertEquals(money("0"), asset.bookValue());
    }

    @Test
    void allocationMustTotalOneHundred() {
        AllocationShare half = AllocationShare.of(1L, new BigDecimal("50"));
        assertThrows(DomainException.class, () -> AllocationRule.define(1L, EXPENSE, List.of(half)));
        AllocationRule rule = AllocationRule.define(1L, EXPENSE,
                List.of(half, AllocationShare.of(2L, new BigDecimal("50"))));
        assertEquals(List.of(money("5.01"), money("5.00")), rule.split(money("10.01")));
    }

    @Test
    void recurringEntryKeepsTheAnchorDayAndFinishes() {
        RecurringEntry entry = RecurringEntry.schedule(1L, 1L, "Alquiler", RecurrenceFrequency.MONTHLY,
                LocalDate.of(2026, 1, 31), LocalDate.of(2026, 3, 31),
                List.of(RecurringLine.of(EXPENSE, money("10"), money("0"), null),
                        RecurringLine.of(ASSET, money("0"), money("10"), null)));
        entry.markGenerated(1L);
        assertEquals(LocalDate.of(2026, 2, 28), entry.getNextRunDate());
        entry.markGenerated(2L);
        assertEquals(LocalDate.of(2026, 3, 31), entry.getNextRunDate());
        entry.markGenerated(3L);
        assertEquals(RecurringStatus.FINISHED, entry.getStatus());
    }

    @Test
    void previousRangeUsesWholeMonths() {
        IncomeStatementResponse.Range range = IncomeStatementService.precedingRange(
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31));
        assertEquals(LocalDate.of(2026, 2, 1), range.fromDate());
        assertEquals(LocalDate.of(2026, 2, 28), range.toDate());
    }

    @Test
    void reversalKeepsTheCostCenter() {
        JournalEntry entry = JournalEntry.draft(1L, 1L, LocalDate.of(2026, 1, 1), "Gasto", "X",
                AccountingPolicy.currency());
        entry.addLine("68.1", "Gasto", AccountClass.EXPENSE, money("10"), money("0"), null, 7L);
        entry.addLine("33.1", "Equipos", AccountClass.ASSET, money("0"), money("10"), null);
        entry.post(null, Instant.EPOCH);
        JournalEntry reversal = entry.voidPosted(null, null, Instant.EPOCH, null);
        assertEquals(7L, reversal.getLines().get(0).getCostCenterId());
    }
}
