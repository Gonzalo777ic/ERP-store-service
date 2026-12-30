package com.valeerp.search;

import com.valeerp.kernel.access.WritePermission;

public enum SearchType {
    CUSTOMER(WritePermission.SALES_CLIENT_READ),
    SALE(WritePermission.SALES_SALE_READ),
    SALE_ORDER(WritePermission.SALES_ORDER_READ),
    INVOICE(WritePermission.ACCOUNTING_INVOICE_READ),
    RECEIVABLE(WritePermission.SALES_COLLECTION_READ);

    private final WritePermission permission;

    SearchType(WritePermission permission) {
        this.permission = permission;
    }

    public WritePermission permission() {
        return permission;
    }
}
