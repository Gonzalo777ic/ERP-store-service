package com.valeerp.accounting;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/ledger-accounts")
@PreAuthorize(AccountingRoles.READ)
public class LedgerAccountController {

    private final LedgerAccountCatalog catalog;

    public LedgerAccountController(LedgerAccountCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<LedgerAccount.Ref> list(@RequestParam Long companyId) {
        return catalog.list(companyId);
    }
}
