package com.valeerp.accounting.overview;

import com.valeerp.accounting.InvoiceSide;
import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.JournalKind;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class AccountingOverviewDtos {

    private AccountingOverviewDtos() {
    }

    public enum InvoiceState { DRAFT, POSTED, PARTIALLY_PAID, PAID, CANCELLED }

    public enum LedgerState { OPEN, PARTIAL, PAID, OVERDUE, CANCELLED }

    public record AccountRef(String code, String name) {
        public static AccountRef of(String code, String name) {
            return code == null || code.isBlank() ? null : new AccountRef(code, name);
        }
    }

    public record CompanyView(Long id, String name, String taxId, boolean defaultCompany) {
    }

    public record JournalView(Long id, Long companyId, String code, String name, JournalKind kind,
                              Long defaultAccountId) {
    }

    public record EntryLineView(Long id, String accountCode, String accountName, BigDecimal debit,
                                BigDecimal credit, String memo, Long costCenterId) {
    }

    public record EntryView(
            String key,
            Long id,
            String number,
            Long journalId,
            LocalDate entryDate,
            String concept,
            String referenceDocument,
            JournalEntryStatus status,
            Long reversalOfId,
            String currency,
            BigDecimal totalDebit,
            BigDecimal totalCredit,
            boolean balanced,
            List<EntryLineView> lines
    ) {
    }

    public record InvoiceLineView(String key, String description, AccountRef account, BigDecimal amount) {
    }

    public record InvoiceView(
            Long id,
            String number,
            InvoiceSide kind,
            String partnerName,
            String partnerDocument,
            LocalDate issueDate,
            LocalDate dueDate,
            InvoiceState status,
            BigDecimal subtotal,
            BigDecimal taxTotal,
            BigDecimal total,
            BigDecimal paidAmount,
            BigDecimal balance,
            String currency,
            Long journalId,
            Long journalEntryId,
            List<InvoiceLineView> lines
    ) {
    }

    public record InstallmentView(Long id, Integer number, LocalDate dueDate, BigDecimal expectedAmount,
                                  BigDecimal paidAmount, LedgerState status) {
    }

    public record LedgerDocumentView(
            Long id,
            String number,
            String partnerName,
            String invoiceNumber,
            LocalDate issueDate,
            LocalDate dueDate,
            BigDecimal totalAmount,
            BigDecimal paidAmount,
            BigDecimal balance,
            String currency,
            LedgerState status,
            AccountRef account,
            List<InstallmentView> installments
    ) {
    }

    public record SummaryView(
            long draftEntries,
            long postedEntries,
            long openInvoices,
            BigDecimal arOpenBalance,
            BigDecimal apOpenBalance,
            long overdueArCount,
            long overdueApCount,
            String currency
    ) {
    }
}
