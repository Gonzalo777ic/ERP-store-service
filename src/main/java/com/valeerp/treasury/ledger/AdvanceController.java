package com.valeerp.treasury.ledger;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.api.PageResponse;
import com.valeerp.treasury.CashMovementVoidRequest;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.AdvanceDtos.ApplyRequest;
import com.valeerp.treasury.ledger.AdvanceDtos.CreateRequest;
import com.valeerp.treasury.ledger.AdvanceDtos.Response;
import com.valeerp.treasury.ledger.AdvanceDtos.Target;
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
@RequestMapping("/api/treasury/advances")
public class AdvanceController {

    private final AdvanceService service;

    public AdvanceController(AdvanceService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<Response> list(@RequestParam Long companyId, @RequestParam CounterpartySide side,
                                       @PageableDefault(size = TreasuryPolicy.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return PageResponse.from(service.list(companyId, side, pageable));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_ADVANCE_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Response create(@RequestBody CreateRequest request) {
        return service.create(request);
    }

    @GetMapping("/{id}/targets")
    public List<Target> targets(@PathVariable Long id) {
        return service.targets(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_ADVANCE_WRITE)
    @PostMapping("/{id}/apply")
    public Response apply(@PathVariable Long id, @RequestBody ApplyRequest request) {
        return service.apply(id, request);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_ADVANCE_WRITE)
    @PostMapping("/{id}/void")
    public Response voidAdvance(@PathVariable Long id, @RequestBody(required = false) CashMovementVoidRequest request) {
        return service.voidAdvance(id, request == null ? null : request.reason());
    }
}
