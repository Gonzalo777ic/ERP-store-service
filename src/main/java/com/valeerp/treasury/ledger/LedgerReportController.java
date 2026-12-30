package com.valeerp.treasury.ledger;

import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.LedgerReportDtos.Aging;
import com.valeerp.treasury.ledger.LedgerReportDtos.Counterparties;
import com.valeerp.treasury.ledger.LedgerReportDtos.Option;
import com.valeerp.treasury.ledger.LedgerReportDtos.Settings;
import com.valeerp.treasury.ledger.LedgerReportDtos.Statement;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Arrays;

@RestController
@RequestMapping("/api/treasury/ledger")
public class LedgerReportController {

    private final CounterpartyDirectory directory;
    private final AccountStatementService statementService;
    private final AgingReportService agingService;

    public LedgerReportController(CounterpartyDirectory directory, AccountStatementService statementService,
                                  AgingReportService agingService) {
        this.directory = directory;
        this.statementService = statementService;
        this.agingService = agingService;
    }

    @GetMapping("/settings")
    public Settings settings() {
        return new Settings(TreasuryPolicy.baseCurrency(),
                Arrays.stream(CounterpartySide.values()).map(s -> new Option(s.name(), s.label())).toList(),
                AgingReportService.bucketOptions());
    }

    @GetMapping("/counterparties")
    public Counterparties counterparties(@RequestParam Long companyId, @RequestParam CounterpartySide side) {
        return directory.counterparties(companyId, side);
    }

    @GetMapping("/statement")
    public Statement statement(
            @RequestParam Long companyId,
            @RequestParam CounterpartySide side,
            @RequestParam Long counterpartyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statementService.statement(companyId, side, counterpartyId, from, to);
    }

    @GetMapping("/aging")
    public Aging aging(
            @RequestParam Long companyId,
            @RequestParam CounterpartySide side,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return agingService.report(companyId, side, asOf);
    }
}
