package com.valeerp.accounting.budget;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.accounting.AccountingRoles;
import com.valeerp.accounting.budget.BudgetDtos.BudgetReport;
import com.valeerp.accounting.budget.BudgetDtos.BudgetRequest;
import com.valeerp.accounting.budget.BudgetDtos.BudgetSummary;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/budgets")
@PreAuthorize(AccountingRoles.READ)
public class BudgetController {

    private final BudgetService service;

    public BudgetController(BudgetService service) {
        this.service = service;
    }

    @GetMapping
    public List<BudgetSummary> list(@RequestParam Long companyId) {
        return service.list(companyId);
    }

    @GetMapping("/{id}")
    public BudgetReport report(@PathVariable Long id) {
        return service.report(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BUDGET_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AccountingRoles.WRITE)
    public BudgetReport create(@RequestBody BudgetRequest request) {
        return service.report(service.create(request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BUDGET_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize(AccountingRoles.WRITE)
    public BudgetReport update(@PathVariable Long id, @RequestBody BudgetRequest request) {
        return service.report(service.update(id, request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BUDGET_UNLINK)
    @PostMapping("/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AccountingRoles.WRITE)
    public void retire(@PathVariable Long id) {
        service.retire(id);
    }
}
