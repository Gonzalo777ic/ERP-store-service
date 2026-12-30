package com.valeerp.accounting;

/** Expresiones de autorización de los endpoints contables. */
public final class AccountingRoles {

    public static final String READ =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACCOUNTANT', 'ROLE_AUDITOR', 'ROLE_INVENTORY_MANAGER')";
    public static final String WRITE =
            "hasAnyAuthority('ROLE_ADMIN', 'ROLE_ACCOUNTANT', 'ROLE_INVENTORY_MANAGER')";

    private AccountingRoles() {
    }
}
