package com.valeerp.accounting.posting;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.JournalKind;

import java.util.List;

/** Operaciones que generan asientos automáticos. */
public enum PostingKind {
    SALE("Ventas", JournalKind.SALES, AccountingPolicy.SALE_REFERENCE_PREFIX,
            List.of(PostingRole.RECEIVABLE, PostingRole.REVENUE, PostingRole.SALES_TAX)),
    PURCHASE("Compras", JournalKind.PURCHASES, "PURCHASE-",
            List.of(PostingRole.INVENTORY, PostingRole.EXPENSE, PostingRole.PURCHASE_TAX, PostingRole.PAYABLE)),
    COLLECTION("Cobros", JournalKind.BANK, "COLLECTION-",
            List.of(PostingRole.CASH, PostingRole.BANK, PostingRole.RECEIVABLE)),
    PAYMENT("Pagos", JournalKind.BANK, "PAYMENT-",
            List.of(PostingRole.PAYABLE, PostingRole.CASH, PostingRole.BANK)),
    COGS("Costo de ventas", JournalKind.MISC, "COGS-",
            List.of(PostingRole.COGS, PostingRole.INVENTORY));

    private final String label;
    private final JournalKind journalKind;
    private final String prefix;
    private final List<PostingRole> roles;

    PostingKind(String label, JournalKind journalKind, String prefix, List<PostingRole> roles) {
        this.label = label;
        this.journalKind = journalKind;
        this.prefix = prefix;
        this.roles = roles;
    }

    public String label() {
        return label;
    }

    public JournalKind journalKind() {
        return journalKind;
    }

    public String reference(String source) {
        return prefix + source;
    }

    public List<PostingRole> roles() {
        return roles;
    }
}
