package com.valeerp.accounting.overview;

import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.overview.AccountingOverviewDtos.EntryView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InvoiceState;
import com.valeerp.accounting.overview.AccountingOverviewDtos.LedgerDocumentView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.LedgerState;
import com.valeerp.accounting.overview.AccountingOverviewDtos.SummaryView;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class AccountingSummaryService {

    private final LedgerOverviewService ledgerService;
    private final DocumentOverviewService documentService;

    public AccountingSummaryService(LedgerOverviewService ledgerService, DocumentOverviewService documentService) {
        this.ledgerService = ledgerService;
        this.documentService = documentService;
    }

    @Transactional(readOnly = true)
    public SummaryView summary(Long companyId) {
        List<EntryView> entries = ledgerService.entries(companyId, null, null, null);
        List<LedgerDocumentView> receivables = documentService.receivables(companyId);
        List<LedgerDocumentView> payables = documentService.payables(companyId);
        long openInvoices = documentService.invoices(companyId).stream()
                .filter(invoice -> invoice.status() == InvoiceState.POSTED
                        || invoice.status() == InvoiceState.PARTIALLY_PAID)
                .count();
        return new SummaryView(
                entries.stream().filter(entry -> entry.status() == JournalEntryStatus.DRAFT).count(),
                entries.stream().filter(entry -> entry.status() == JournalEntryStatus.POSTED).count(),
                openInvoices,
                openBalance(receivables).amount(),
                openBalance(payables).amount(),
                overdue(receivables),
                overdue(payables),
                AccountingOverviewPolicy.currency()
        );
    }

    private static Money openBalance(List<LedgerDocumentView> documents) {
        Money total = AccountingOverviewPolicy.zero();
        for (LedgerDocumentView document : documents) {
            if (document.status() != LedgerState.PAID && document.status() != LedgerState.CANCELLED) {
                total = total.plus(Money.of(document.balance(), document.currency()));
            }
        }
        return total;
    }

    private static long overdue(List<LedgerDocumentView> documents) {
        return documents.stream().filter(document -> document.status() == LedgerState.OVERDUE).count();
    }
}
