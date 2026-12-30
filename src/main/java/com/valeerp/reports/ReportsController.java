package com.valeerp.reports;

import com.valeerp.kernel.error.Problems;
import jakarta.servlet.http.HttpServletRequest;
import com.valeerp.reports.ReportDtos.ArKpiReport;
import com.valeerp.reports.ReportDtos.ReportsHubSummary;
import com.valeerp.reports.ReportDtos.SalesKpiReport;
import com.valeerp.reports.ReportDtos.StockKpiReport;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportsController {

    private static final String READERS = "hasAnyAuthority('ROLE_ADMIN', 'ROLE_AUDITOR')";

    private final ReportsHubService hubService;
    private final SalesReportService salesService;
    private final StockReportService stockService;
    private final ReceivableReportService receivableService;

    public ReportsController(ReportsHubService hubService,
                             SalesReportService salesService,
                             StockReportService stockService,
                             ReceivableReportService receivableService) {
        this.hubService = hubService;
        this.salesService = salesService;
        this.stockService = stockService;
        this.receivableService = receivableService;
    }

    @GetMapping("/hub")
    @PreAuthorize(READERS)
    public ReportsHubSummary hub() {
        return hubService.summary();
    }

    @GetMapping("/sales")
    @PreAuthorize(READERS)
    public SalesKpiReport sales() {
        return salesService.report();
    }

    @GetMapping("/stock")
    @PreAuthorize(READERS)
    public StockKpiReport stock() {
        return stockService.report();
    }

    @GetMapping("/ar")
    @PreAuthorize(READERS)
    public ArKpiReport receivables() {
        return receivableService.report();
    }

    @ExceptionHandler(ReportSourceUnavailableException.class)
    public ResponseEntity<Object> sourceUnavailable(ReportSourceUnavailableException exception,
                                                    HttpServletRequest request) {
        return Problems.response(Problems.withCode(HttpStatus.SERVICE_UNAVAILABLE,
                ReportSourceUnavailableException.CODE, exception.getMessage(), request.getRequestURI()));
    }
}
