package com.valeerp.accounting.recurring;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class RecurringDtos {

    private RecurringDtos() {
    }

    public record LineRequest(String accountCode, BigDecimal debit, BigDecimal credit, Long costCenterId) {
    }

    public record RecurringRequest(Long companyId, Long journalId, String concept, RecurrenceFrequency frequency,
                                   LocalDate startDate, LocalDate endDate, List<LineRequest> lines) {
    }

    public record LineView(LedgerAccount.Ref account, BigDecimal debit, BigDecimal credit, Long costCenterId) {
    }

    public record RecurringView(Long id, Long journalId, String concept, RecurrenceFrequency frequency,
                                LocalDate startDate, LocalDate endDate, LocalDate nextRunDate, int generatedCount,
                                Long lastEntryId, String lastError, RecurringStatus status, BigDecimal total,
                                String currency, List<LineView> lines,
                                java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

        static RecurringView from(RecurringEntry entry) {
            return new RecurringView(entry.getId(), entry.getJournalId(), entry.getConcept(), entry.getFrequency(),
                    entry.getStartDate(), entry.getEndDate(), entry.getNextRunDate(), entry.getGeneratedCount(),
                    entry.getLastEntryId(), entry.getLastError(), entry.getStatus(), entry.total().amount(),
                    AccountingPolicy.currency(),
                    entry.getLines().stream().map(line -> new LineView(line.account().ref(),
                            line.debit().amount(), line.credit().amount(), line.costCenterId())).toList(),
                    entry.getCreatedAt(), entry.getCreatedBy(), entry.getUpdatedAt(), entry.getUpdatedBy());
        }
    }

    public record RunResult(int generated, int failed) {
    }
}
