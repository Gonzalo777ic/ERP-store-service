package com.valeerp.treasury;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.api.PageResponse;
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

@RestController
@RequestMapping("/api/treasury/cash-sessions")
public class CashSessionController {

    private final CashSessionService cashSessionService;

    public CashSessionController(CashSessionService cashSessionService) {
        this.cashSessionService = cashSessionService;
    }

    @GetMapping
    public PageResponse<CashSessionResponse> list(
            @RequestParam Long cashRegisterId,
            @PageableDefault(size = TreasuryPolicy.DEFAULT_PAGE_SIZE) Pageable pageable) {
        return PageResponse.from(
                cashSessionService.listByRegister(cashRegisterId, pageable).map(this::toResponse));
    }

    @GetMapping("/{id}")
    public CashSessionResponse get(@PathVariable Long id) {
        return toResponse(cashSessionService.require(id));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_CASH_SESSION_CREATE)
    @PostMapping("/open")
    @ResponseStatus(HttpStatus.CREATED)
    public CashSessionResponse open(@RequestBody CashSessionOpenRequest request) {
        return toResponse(cashSessionService.open(request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_CASH_SESSION_WRITE)
    @PostMapping("/{id}/close")
    public CashSessionResponse close(@PathVariable Long id, @RequestBody CashSessionCloseRequest request) {
        return toResponse(cashSessionService.close(id, request));
    }

    private CashSessionResponse toResponse(CashSession session) {
        return CashSessionResponse.from(session, cashSessionService.balanceOf(session));
    }
}
