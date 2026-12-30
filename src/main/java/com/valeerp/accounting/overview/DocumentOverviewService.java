package com.valeerp.accounting.overview;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.InvoiceDocument;
import com.valeerp.accounting.InvoiceDocumentRepository;
import com.valeerp.accounting.InvoiceDocumentStatus;
import com.valeerp.accounting.InvoiceSide;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.LedgerProperties;
import com.valeerp.accounting.overview.AccountingOverviewDtos.AccountRef;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InstallmentView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InvoiceLineView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InvoiceState;
import com.valeerp.accounting.overview.AccountingOverviewDtos.InvoiceView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.LedgerDocumentView;
import com.valeerp.accounting.overview.AccountingOverviewDtos.LedgerState;
import com.valeerp.kernel.Money;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerRepository;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.AccountsPayableRepository;
import com.valeerp.payable.PayableInstallment;
import com.valeerp.payable.PayableInstallmentStatus;
import com.valeerp.payable.PayableStatus;
import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.Installment;
import com.valeerp.store.service.model.InstallmentStatus;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Facturas, cuentas por cobrar y cuentas por pagar para las pantallas contables. */
@Service
@Transactional(readOnly = true)
public class DocumentOverviewService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "issueDate", "id");

    private final InvoiceDocumentRepository invoiceRepository;
    private final JournalEntryRepository entryRepository;
    private final AccountsPayableRepository payableRepository;
    private final AccountsReceivableRepository receivableRepository;
    private final PartnerRepository partnerRepository;
    private final ReceivableDescriptor receivableDescriptor;
    private final LedgerProperties ledger;
    private final Clock clock;

    public DocumentOverviewService(InvoiceDocumentRepository invoiceRepository,
                                   JournalEntryRepository entryRepository,
                                   AccountsPayableRepository payableRepository,
                                   AccountsReceivableRepository receivableRepository,
                                   PartnerRepository partnerRepository,
                                   ReceivableDescriptor receivableDescriptor,
                                   LedgerProperties ledger,
                                   Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.entryRepository = entryRepository;
        this.payableRepository = payableRepository;
        this.receivableRepository = receivableRepository;
        this.partnerRepository = partnerRepository;
        this.receivableDescriptor = receivableDescriptor;
        this.ledger = ledger;
        this.clock = clock;
    }

    public List<InvoiceView> invoices(Long companyId) {
        List<InvoiceDocument> invoices = invoiceRepository.findByCompanyId(companyId, NEWEST_FIRST);
        Map<Long, Partner> partners = partners(invoices.stream().map(InvoiceDocument::getPartnerId).toList());
        List<Long> entryIds = invoices.stream().map(InvoiceDocument::getProposedJournalEntryId)
                .filter(Objects::nonNull).toList();
        Map<Long, Long> journalByEntry = new HashMap<>();
        for (JournalEntry entry : entryRepository.findAllById(entryIds)) {
            journalByEntry.put(entry.getId(), entry.getJournalId());
        }
        return invoices.stream().map(invoice -> {
            Partner partner = partners.get(invoice.getPartnerId());
            Long entryId = invoice.getProposedJournalEntryId();
            return new InvoiceView(
                    invoice.getId(),
                    invoice.getDocumentNumber(),
                    invoice.getSide(),
                    partnerName(partner, invoice.getPartnerId()),
                    partner == null ? "" : Objects.toString(partner.getDocumentNumber(), ""),
                    invoice.getIssueDate(),
                    invoice.getDueDate(),
                    invoiceState(invoice),
                    invoice.untaxed().amount(),
                    invoice.tax().amount(),
                    invoice.total().amount(),
                    invoice.paidAmount().amount(),
                    invoice.residual().amount(),
                    invoice.getCurrencyCode(),
                    entryId == null ? null : journalByEntry.get(entryId),
                    entryId,
                    invoiceLines(invoice)
            );
        }).toList();
    }

    /** Las cuentas por cobrar pertenecen a la compañía activa. */
    public List<LedgerDocumentView> receivables(Long companyId) {
        if (!CompanyContext.current().equals(companyId)) {
            return List.of();
        }
        LocalDate today = AccountingOverviewPolicy.today(clock);
        List<AccountsReceivable> receivables = receivableRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        Map<Long, String> names = receivableDescriptor.customerNames(receivables);
        AccountRef account = AccountRef.of(ledger.receivableCode(), ledger.receivableName());
        return receivables.stream().map(receivable -> {
            Sale sale = receivable.getSale();
            LocalDate dueDate = ReceivableDescriptor.dueDate(receivable);
            Money paid = receivable.paidAmount();
            Money balance = receivable.balance();
            LedgerState state;
            if (receivable.getStatus() == AccountsReceivableStatus.CANCELLED) {
                state = LedgerState.CANCELLED;
            } else if (receivable.getStatus() == AccountsReceivableStatus.PAID || !balance.isPositive()) {
                state = LedgerState.PAID;
            } else {
                state = openState(dueDate, paid, today);
            }
            String fiscal = ReceivableDescriptor.fiscalNumber(sale);
            List<InstallmentView> installments = receivable.getInstallments().stream()
                    .sorted(Comparator.comparing(Installment::getNumber))
                    .map(i -> new InstallmentView(i.getId(), i.getNumber(), i.getDueDate(),
                            i.expected().amount(), i.paid().amount(),
                            installmentState(i.getStatus() == InstallmentStatus.PAID, i.getDueDate(), i.paid(), today)))
                    .toList();
            return new LedgerDocumentView(
                    receivable.getId(),
                    ReceivableDescriptor.number(receivable),
                    ReceivableDescriptor.customerName(sale, names),
                    fiscal != null ? fiscal : AccountingOverviewPolicy.SALE_PREFIX + sale.getId(),
                    sale.getSaleDate().toLocalDate(),
                    dueDate,
                    receivable.total().amount(),
                    paid.amount(),
                    balance.amount(),
                    receivable.getCurrencyCode(),
                    state,
                    account,
                    installments
            );
        }).toList();
    }

    public List<LedgerDocumentView> payables(Long companyId) {
        LocalDate today = AccountingOverviewPolicy.today(clock);
        List<AccountsPayable> payables = payableRepository.findByCompanyId(companyId, NEWEST_FIRST);
        Map<Long, Partner> partners = partners(payables.stream().map(AccountsPayable::getPartnerId).toList());
        AccountRef account = AccountRef.of(ledger.payableCode(), ledger.payableName());
        return payables.stream().map(payable -> {
            List<PayableInstallment> schedule = payable.getInstallments().stream()
                    .sorted(Comparator.comparing(PayableInstallment::getNumber))
                    .toList();
            LocalDate dueDate = schedule.stream()
                    .filter(i -> i.getStatus() != PayableInstallmentStatus.PAID)
                    .map(PayableInstallment::getDueDate)
                    .min(Comparator.naturalOrder())
                    .orElseGet(() -> schedule.stream().map(PayableInstallment::getDueDate)
                            .max(Comparator.naturalOrder()).orElse(payable.getIssueDate()));
            Money paid = payable.paidAmount();
            Money balance = payable.balance();
            LedgerState state;
            if (payable.getStatus() == PayableStatus.VOIDED) {
                state = LedgerState.CANCELLED;
            } else if (payable.getStatus() == PayableStatus.PAID || !balance.isPositive()) {
                state = LedgerState.PAID;
            } else {
                state = openState(dueDate, paid, today);
            }
            List<InstallmentView> installments = schedule.stream()
                    .map(i -> new InstallmentView(i.getId(), i.getNumber(), i.getDueDate(),
                            i.expected().amount(), i.paid().amount(),
                            installmentState(i.getStatus() == PayableInstallmentStatus.PAID, i.getDueDate(),
                                    i.paid(), today)))
                    .toList();
            return new LedgerDocumentView(
                    payable.getId(),
                    AccountingOverviewPolicy.PAYABLE_PREFIX + payable.getId(),
                    partnerName(partners.get(payable.getPartnerId()), payable.getPartnerId()),
                    payable.getDocumentNumber(),
                    payable.getIssueDate(),
                    dueDate,
                    payable.total().amount(),
                    paid.amount(),
                    balance.amount(),
                    payable.getCurrencyCode(),
                    state,
                    account,
                    installments
            );
        }).toList();
    }

    private List<InvoiceLineView> invoiceLines(InvoiceDocument invoice) {
        AccountRef base = invoice.getSide() == InvoiceSide.CUSTOMER
                ? AccountRef.of(ledger.revenueCode(), ledger.revenueName())
                : AccountRef.of(ledger.expenseCode(), ledger.expenseName());
        List<InvoiceLineView> lines = new ArrayList<>();
        lines.add(new InvoiceLineView("untaxed", AccountingOverviewPolicy.UNTAXED_LINE, base,
                invoice.untaxed().amount()));
        if (invoice.tax().isPositive()) {
            lines.add(new InvoiceLineView("tax", AccountingOverviewPolicy.TAX_LINE,
                    AccountRef.of(ledger.taxCode(), ledger.taxName()), invoice.tax().amount()));
        }
        return lines;
    }

    private Map<Long, Partner> partners(Collection<Long> ids) {
        Map<Long, Partner> byId = new HashMap<>();
        if (ids.isEmpty()) {
            return byId;
        }
        for (Partner partner : partnerRepository.findAllById(ids)) {
            byId.put(partner.getId(), partner);
        }
        return byId;
    }

    private static String partnerName(Partner partner, Long id) {
        return partner == null ? AccountingOverviewPolicy.UNKNOWN_PARTNER_PREFIX + id : partner.getName();
    }

    private static InvoiceState invoiceState(InvoiceDocument invoice) {
        InvoiceDocumentStatus status = invoice.getStatus();
        return switch (status) {
            case DRAFT -> InvoiceState.DRAFT;
            case PAID -> InvoiceState.PAID;
            case CANCELLED -> InvoiceState.CANCELLED;
            case POSTED -> invoice.paidAmount().isPositive() ? InvoiceState.PARTIALLY_PAID : InvoiceState.POSTED;
        };
    }

    private static LedgerState installmentState(boolean settled, LocalDate dueDate, Money paid, LocalDate today) {
        return settled ? LedgerState.PAID : openState(dueDate, paid, today);
    }

    private static LedgerState openState(LocalDate dueDate, Money paid, LocalDate today) {
        if (dueDate.isBefore(today)) {
            return LedgerState.OVERDUE;
        }
        return paid.isPositive() ? LedgerState.PARTIAL : LedgerState.OPEN;
    }
}
