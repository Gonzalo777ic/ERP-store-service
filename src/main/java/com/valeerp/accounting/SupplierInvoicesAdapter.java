package com.valeerp.accounting;

import com.valeerp.payable.SupplierInvoices;
import org.springframework.stereotype.Component;

@Component
public class SupplierInvoicesAdapter implements SupplierInvoices {

    private final InvoiceDocumentService invoices;

    public SupplierInvoicesAdapter(InvoiceDocumentService invoices) {
        this.invoices = invoices;
    }

    @Override
    public SupplierInvoice require(Long id) {
        InvoiceDocument invoice = invoices.require(id);
        return new SupplierInvoice(invoice.getId(), invoice.getCompanyId(), invoice.getPartnerId(),
                invoice.getDocumentNumber(), invoice.getIssueDate(), invoice.getDueDate(), invoice.total(),
                invoice.getSide() == InvoiceSide.VENDOR);
    }

    @Override
    public Long voidByReversal(Long id) {
        return invoices.voidByReversal(id).getProposedJournalEntryId();
    }
}
