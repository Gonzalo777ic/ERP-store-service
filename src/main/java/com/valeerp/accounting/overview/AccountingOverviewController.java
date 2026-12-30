package com.valeerp.accounting.overview;

import com.valeerp.accounting.JournalEntryStatus;
import com.valeerp.accounting.overview.AccountingOverviewDtos.CompanyView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.EntryView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InvoiceView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.JournalView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.LedgerDocumentView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.SummaryView;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/overview")
@PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACCOUNTANT', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')")
public class AccountingOverviewController {

    private final LedgerOverviewService ledgerService;
    private final DocumentOverviewService documentService;
    private final AccountingSummaryService summaryService;
    private final AccountingCompanyService companyService;

    public AccountingOverviewController(LedgerOverviewService ledgerService,
                                        DocumentOverviewService documentService,
                                        AccountingSummaryService summaryService,
                                        AccountingCompanyService companyService) {
        this.ledgerService = ledgerService;
        this.documentService = documentService;
        this.summaryService = summaryService;
        this.companyService = companyService;
    }

    @GetMapping("/companies")
    public List<CompanyView> companies() {
        return companyService.companies();
    }

    @GetMapping("/summary")
    public SummaryView summary(@RequestParam(required = false) Long companyId) {
        return summaryService.summary(companyService.resolve(companyId));
    }

    @GetMapping("/journals")
    public List<JournalView> journals(@RequestParam(required = false) Long companyId) {
        return ledgerService.journals(companyService.resolve(companyId));
    }

    @GetMapping("/entries")
    public List<EntryView> entries(@RequestParam(required = false) Long companyId,
                                   @RequestParam(required = false) Long journalId,
                                   @RequestParam(required = false) JournalEntryStatus status,
                                   @RequestParam(required = false) String search) {
        return ledgerService.entries(companyService.resolve(companyId), journalId, status, search);
    }

    @GetMapping("/invoices")
    public List<InvoiceView> invoices(@RequestParam(required = false) Long companyId) {
        return documentService.invoices(companyService.resolve(companyId));
    }

    @GetMapping("/accounts-receivable")
    public List<LedgerDocumentView> receivables(@RequestParam(required = false) Long companyId) {
        return documentService.receivables(companyService.resolve(companyId));
    }

    @GetMapping("/accounts-payable")
    public List<LedgerDocumentView> payables(@RequestParam(required = false) Long companyId) {
        return documentService.payables(companyService.resolve(companyId));
    }
}
