package com.valeerp.accounting.costcenter;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.accounting.AccountingRoles;
import com.valeerp.accounting.costcenter.CostCenterDtos.CenterRequest;
import com.valeerp.accounting.costcenter.CostCenterDtos.CenterView;
import com.valeerp.accounting.costcenter.CostCenterDtos.ResultReport;
import com.valeerp.accounting.costcenter.CostCenterDtos.RuleRequest;
import com.valeerp.accounting.costcenter.CostCenterDtos.RuleView;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/accounting/cost-centers")
@PreAuthorize(AccountingRoles.READ)
public class CostCenterController {

    private final CostCenterService service;

    public CostCenterController(CostCenterService service) {
        this.service = service;
    }

    @GetMapping
    public List<CenterView> list(@RequestParam Long companyId) {
        return service.list(companyId).stream().map(CenterView::from).toList();
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AccountingRoles.WRITE)
    public CenterView create(@RequestBody CenterRequest request) {
        return CenterView.from(service.create(request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize(AccountingRoles.WRITE)
    public CenterView update(@PathVariable Long id, @RequestBody CenterRequest request) {
        return CenterView.from(service.update(id, request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_UNLINK)
    @PostMapping("/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AccountingRoles.WRITE)
    public void retire(@PathVariable Long id) {
        service.retire(id);
    }

    @GetMapping("/rules")
    public List<RuleView> rules(@RequestParam Long companyId) {
        return service.rules(companyId).stream().map(RuleView::from).toList();
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_CREATE)
    @PostMapping("/rules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(AccountingRoles.WRITE)
    public RuleView createRule(@RequestBody RuleRequest request) {
        return RuleView.from(service.createRule(request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_WRITE)
    @PutMapping("/rules/{id}")
    @PreAuthorize(AccountingRoles.WRITE)
    public RuleView updateRule(@PathVariable Long id, @RequestBody RuleRequest request) {
        return RuleView.from(service.updateRule(id, request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_COST_CENTER_UNLINK)
    @PostMapping("/rules/{id}/retire")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize(AccountingRoles.WRITE)
    public void retireRule(@PathVariable Long id) {
        service.retireRule(id);
    }

    @GetMapping("/results")
    public ResultReport results(@RequestParam Long companyId,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                                @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return service.results(companyId, fromDate, toDate);
    }
}
