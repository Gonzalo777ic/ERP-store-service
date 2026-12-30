package com.valeerp.accounting.posting;

import com.valeerp.accounting.AccountClass;

/** Cuentas que usan los asientos automáticos. */
public enum PostingRole {
    RECEIVABLE("Cuentas por cobrar", AccountClass.ASSET),
    REVENUE("Ingresos por ventas", AccountClass.INCOME),
    SALES_TAX("Impuesto de ventas", AccountClass.LIABILITY),
    INVENTORY("Inventario", AccountClass.ASSET),
    PURCHASE_TAX("Impuesto de compras", AccountClass.LIABILITY),
    PAYABLE("Cuentas por pagar", AccountClass.LIABILITY),
    EXPENSE("Gastos de compras", AccountClass.EXPENSE),
    COGS("Costo de ventas", AccountClass.EXPENSE),
    CASH("Caja", AccountClass.ASSET),
    BANK("Bancos", AccountClass.ASSET);

    private final String label;
    private final AccountClass accountClass;

    PostingRole(String label, AccountClass accountClass) {
        this.label = label;
        this.accountClass = accountClass;
    }

    public String label() {
        return label;
    }

    public AccountClass accountClass() {
        return accountClass;
    }
}
