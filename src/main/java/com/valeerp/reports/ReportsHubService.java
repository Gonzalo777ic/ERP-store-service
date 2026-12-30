package com.valeerp.reports;

import com.valeerp.reports.ReportDtos.ArKpiReport;
import com.valeerp.reports.ReportDtos.ReportMoney;
import com.valeerp.reports.ReportDtos.ReportsHubSummary;
import com.valeerp.reports.ReportDtos.StockKpiReport;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

@Service
public class ReportsHubService {

    private final SalesReportService salesReportService;
    private final StockReportService stockReportService;
    private final ReceivableReportService receivableReportService;
    private final Clock clock;

    public ReportsHubService(SalesReportService salesReportService,
                             StockReportService stockReportService,
                             ReceivableReportService receivableReportService,
                             Clock clock) {
        this.salesReportService = salesReportService;
        this.stockReportService = stockReportService;
        this.receivableReportService = receivableReportService;
        this.clock = clock;
    }

    public ReportsHubSummary summary() {
        StockKpiReport stock = stockReportService.report();
        SalesReportService.MonthTotals sales = salesReportService.currentMonth();
        ArKpiReport receivables = receivableReportService.report();
        return new ReportsHubSummary(
                Instant.now(clock),
                ReportMoney.of(sales.netSales()),
                sales.orderCount(),
                stock.belowMinCount(),
                stock.totalOnHandUnits(),
                receivables.openBalance(),
                receivables.overdueDocumentCount()
        );
    }
}
