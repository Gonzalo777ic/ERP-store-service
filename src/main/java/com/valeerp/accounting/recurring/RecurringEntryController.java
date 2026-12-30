package com.valeerp.accounting.recurring;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.accounting.AccountingRoles;
import com.valeerp.accounting.recurring.RecurringDtos.RecurringRequest;
import com.valeerp.accounting.recurring.RecurringDtos.RecurringView;
import com.valeerp.accounting.recurring.RecurringDtos.RunResult;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/accounting/recurring-entries")
@PreAuthorize(AccountingRoles.READ)
public class RecurringEntryController {

    private final RecurringEntryService service;

    public RecurringEntryController(RecurringEntryService service) {
        this.service = service;
    }

    @GetMapping
    public List<RecurringView> list(@RequestParam Long companyId) {
        return service.list(companyId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_RECURRING_ENTRY_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AccountingRoles.WRITE)
    public RecurringView create(@RequestBody RecurringRequest request) {
        return service.create(request);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_RECURRING_ENTRY_WRITE)
    @PostMapping("/{id}/pause")
    @PreAuthorize(AccountingRoles.WRITE)
    public RecurringView pause(@PathVariable Long id) {
        return service.pause(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_RECURRING_ENTRY_WRITE)
    @PostMapping("/{id}/resume")
    @PreAuthorize(AccountingRoles.WRITE)
    public RecurringView resume(@PathVariable Long id) {
        return service.resume(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_RECURRING_ENTRY_UNLINK)
    @PostMapping("/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AccountingRoles.WRITE)
    public void retire(@PathVariable Long id) {
        service.retire(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_RECURRING_ENTRY_WRITE)
    @PostMapping("/run")
    @PreAuthorize(AccountingRoles.WRITE)
    public RunResult run(@RequestParam Long companyId) {
        return service.runDue(companyId);
    }
}
