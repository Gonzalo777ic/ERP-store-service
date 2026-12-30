package com.valeerp.treasury;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;

@RestController
@RequestMapping("/api/treasury/cash-flow")
public class CashFlowController {

    private final CashFlowService service;

    public CashFlowController(CashFlowService service) {
        this.service = service;
    }

    @GetMapping("/settings")
    public CashFlowResponse.Settings settings() {
        return new CashFlowResponse.Settings(TreasuryPolicy.CASH_FLOW_DEFAULT_DAYS, TreasuryPolicy.CASH_FLOW_MAX_DAYS,
                TreasuryPolicy.baseCurrency(),
                Arrays.stream(CashFlowGrouping.values())
                        .map(g -> new CashFlowResponse.Option(g.name(), g.label()))
                        .toList());
    }

    @GetMapping
    public CashFlowResponse project(
            @RequestParam Long companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) CashFlowGrouping grouping,
            @RequestParam(required = false) BigDecimal openingBalance,
            @RequestParam(defaultValue = "true") boolean includeOverdue) {
        return service.project(companyId, from, to, grouping, openingBalance, includeOverdue);
    }
}
