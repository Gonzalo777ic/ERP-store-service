package com.valeerp.treasury;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.treasury.BankStatementResponses.Detail;
import com.valeerp.treasury.BankStatementResponses.ImportRequest;
import com.valeerp.treasury.BankStatementResponses.MatchRequest;
import com.valeerp.treasury.BankStatementResponses.Movement;
import com.valeerp.treasury.BankStatementResponses.Settings;
import com.valeerp.treasury.BankStatementResponses.Summary;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/treasury/bank-statements")
public class BankReconciliationController {

    private final BankReconciliationService service;

    public BankReconciliationController(BankReconciliationService service) {
        this.service = service;
    }

    @GetMapping("/settings")
    public Settings settings() {
        return new Settings(BankStatementCsvParser.TEMPLATE, TreasuryPolicy.BANK_STATEMENT_MAX_LINES,
                TreasuryPolicy.RECONCILIATION_WINDOW_DAYS, TreasuryPolicy.baseCurrency());
    }

    @GetMapping
    public PageResponse<Summary> list(@RequestParam Long companyId,
                                      @PageableDefault(size = TreasuryPolicy.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return PageResponse.from(service.list(companyId, pageable).map(Summary::from));
    }

    @GetMapping("/{id}")
    public Detail get(@PathVariable Long id) {
        return service.detail(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Detail importCsv(@RequestBody ImportRequest request) {
        return service.importCsv(request);
    }

    @GetMapping("/{id}/lines/{lineId}/candidates")
    public List<Movement> candidates(@PathVariable Long id, @PathVariable Long lineId) {
        return service.candidates(id, lineId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_WRITE)
    @PostMapping("/{id}/lines/{lineId}/match")
    public Detail match(@PathVariable Long id, @PathVariable Long lineId, @RequestBody MatchRequest request) {
        return service.match(id, lineId, request.movementId());
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_WRITE)
    @PostMapping("/{id}/lines/{lineId}/unmatch")
    public Detail unmatch(@PathVariable Long id, @PathVariable Long lineId) {
        return service.unmatch(id, lineId);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_WRITE)
    @PostMapping("/{id}/close")
    public Detail close(@PathVariable Long id) {
        return service.close(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_WRITE)
    @PostMapping("/{id}/reopen")
    public Detail reopen(@PathVariable Long id) {
        return service.reopen(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_BANK_STATEMENT_WRITE)
    @PostMapping("/{id}/cancel")
    public Detail cancel(@PathVariable Long id) {
        return service.cancel(id);
    }
}
