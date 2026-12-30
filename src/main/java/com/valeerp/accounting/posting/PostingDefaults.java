package com.valeerp.accounting.posting;

import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerProperties;

/** Cuentas por defecto tomadas de la configuración de despliegue. */
public final class PostingDefaults {

    private PostingDefaults() {
    }

    public static LedgerAccount.Ref of(LedgerProperties ledger, PostingRole role) {
        String code;
        String name;
        switch (role) {
            case RECEIVABLE -> { code = ledger.receivableCode(); name = ledger.receivableName(); }
            case REVENUE -> { code = ledger.revenueCode(); name = ledger.revenueName(); }
            case SALES_TAX -> { code = ledger.taxCode(); name = ledger.taxName(); }
            case INVENTORY -> { code = ledger.inventoryCode(); name = ledger.inventoryName(); }
            case PURCHASE_TAX -> { code = ledger.purchaseTaxCode(); name = ledger.purchaseTaxName(); }
            case PAYABLE -> { code = ledger.payableCode(); name = ledger.payableName(); }
            case EXPENSE -> { code = ledger.expenseCode(); name = ledger.expenseName(); }
            case COGS -> { code = ledger.cogsCode(); name = ledger.cogsName(); }
            case CASH -> { code = ledger.cashCode(); name = ledger.cashName(); }
            case BANK -> { code = ledger.bankCode(); name = ledger.bankName(); }
            default -> throw new IllegalArgumentException(role.name());
        }
        return new LedgerAccount.Ref(code, name, role.accountClass());
    }
}
