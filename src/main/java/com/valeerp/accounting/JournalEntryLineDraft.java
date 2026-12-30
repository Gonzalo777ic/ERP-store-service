package com.valeerp.accounting;

import java.math.BigDecimal;

public record JournalEntryLineDraft(
        String accountCode,
        String accountName,
        String accountClass,
        BigDecimal debit,
        BigDecimal credit,
        String memo,
        Long costCenterId
) {

    public JournalEntryLineDraft(String accountCode, String accountName, String accountClass,
                                 BigDecimal debit, BigDecimal credit, String memo) {
        this(accountCode, accountName, accountClass, debit, credit, memo, null);
    }

    public static JournalEntryLineDraft debit(LedgerAccount account, BigDecimal amount, String memo,
                                              Long costCenterId) {
        return new JournalEntryLineDraft(account.code(), account.name(), account.accountClass().name(),
                amount, BigDecimal.ZERO, memo, costCenterId);
    }

    public static JournalEntryLineDraft credit(LedgerAccount account, BigDecimal amount, String memo,
                                               Long costCenterId) {
        return new JournalEntryLineDraft(account.code(), account.name(), account.accountClass().name(),
                BigDecimal.ZERO, amount, memo, costCenterId);
    }
}
