package com.valeerp.dashboard;

import com.valeerp.accounting.AccountingReportService;
import com.valeerp.accounting.BalanceSheetResponse;
import com.valeerp.accounting.BalanceSheetSectionResponse.BalanceSheetAccountResponse;
import com.valeerp.accounting.LedgerProperties;
import com.valeerp.dashboard.DashboardDtos.Item;
import com.valeerp.dashboard.DashboardDtos.Kpis;
import com.valeerp.dashboard.DashboardDtos.Point;
import com.valeerp.dashboard.DashboardDtos.Widget;
import com.valeerp.kernel.ErpLinks;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.reports.ReceivableReportService;
import com.valeerp.reports.ReceivableReportStatus;
import com.valeerp.reports.ReportDtos.ArKpiDocument;
import com.valeerp.reports.ReportDtos.ArKpiReport;
import com.valeerp.reports.ReportDtos.ReportMoney;
import com.valeerp.reports.ReportDtos.SalesKpiPoint;
import com.valeerp.reports.ReportPolicy;
import com.valeerp.reports.SalesReportService;
import com.valeerp.reports.SalesReportService.MonthTotals;
import com.valeerp.treasury.CashFlowResponse;
import com.valeerp.treasury.CashFlowService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class DashboardKpiService {

    private static final String SEPARATOR = " · ";
    private static final String OVERDUE_LABEL = "Vencido";

    private final SalesReportService sales;
    private final ReceivableReportService receivables;
    private final AccountingReportService accounting;
    private final LedgerProperties ledger;
    private final CashFlowService cashFlow;
    private final Clock clock;
    private final int topItems;

    public DashboardKpiService(SalesReportService sales, ReceivableReportService receivables,
                               AccountingReportService accounting, LedgerProperties ledger, CashFlowService cashFlow,
                               Clock clock, @Value("${valeerp.dashboard.top-items}") int topItems) {
        this.sales = sales;
        this.receivables = receivables;
        this.accounting = accounting;
        this.ledger = ledger;
        this.cashFlow = cashFlow;
        this.clock = clock;
        this.topItems = topItems;
    }

    @Transactional(readOnly = true)
    public Kpis kpis(List<String> requested) {
        List<DashboardWidget> widgets = requested == null || requested.isEmpty()
                ? List.of(DashboardWidget.values())
                : requested.stream().map(DashboardWidget::find).flatMap(Optional::stream).distinct().toList();
        ArKpiReport ar = widgets.stream().anyMatch(w -> w == DashboardWidget.AR_OUTSTANDING
                || w == DashboardWidget.AR_OVERDUE || w == DashboardWidget.AR_AGING) ? receivables.report() : null;
        return new Kpis(widgets.stream().map(widget -> compute(widget, ar)).toList());
    }

    private Widget compute(DashboardWidget widget, ArKpiReport ar) {
        return switch (widget) {
            case SALES_TODAY -> salesTotal(widget, sales.today());
            case SALES_MONTH -> salesTotal(widget, sales.currentMonth());
            case SALES_TREND -> salesTrend();
            case CASH_BALANCE -> cashBalance();
            case CASH_FLOW -> cashFlow();
            case AR_OUTSTANDING -> receivable(widget, ar.openBalance(), ar.openDocumentCount(), List.of(),
                    ar.documents().stream().sorted(byBalance()).toList());
            case AR_OVERDUE -> receivable(widget, ar.overdueBalance(), ar.overdueDocumentCount(), List.of(),
                    overdue(ar));
            case AR_AGING -> receivable(widget, ar.openBalance(), ar.openDocumentCount(),
                    ar.aging().stream().map(b -> new Point(b.label(), b.balance().amount())).toList(),
                    overdue(ar));
        };
    }

    private static Widget salesTotal(DashboardWidget code, MonthTotals totals) {
        return new Widget(code, totals.netSales().amount(), totals.netSales().currency(), totals.orderCount(),
                List.of(), List.of());
    }

    private Widget salesTrend() {
        List<SalesKpiPoint> trend = sales.trend();
        Money total = ReportPolicy.zero();
        long orders = 0;
        for (SalesKpiPoint point : trend) {
            total = total.plus(ReportPolicy.money(point.netSales().amount()));
            orders += point.orderCount();
        }
        List<Point> series = trend.stream().map(p -> new Point(p.label(), p.netSales().amount())).toList();
        return new Widget(DashboardWidget.SALES_TREND, total.amount(), total.currency(), orders, series, List.of());
    }

    /** Saldo contable de las cuentas de caja y bancos. */
    private Widget cashBalance() {
        BalanceSheetResponse sheet = accounting.balanceSheet(CompanyContext.current(), ReportPolicy.today(clock));
        Map<String, BigDecimal> balances = new HashMap<>();
        sheet.sections().forEach(section -> {
            for (BalanceSheetAccountResponse account : section.accounts()) {
                balances.put(account.accountCode(), account.balance());
            }
        });
        Map<String, String> accounts = new LinkedHashMap<>();
        accounts.put(ledger.cashCode(), ledger.cashName());
        accounts.putIfAbsent(ledger.bankCode(), ledger.bankName());
        Money total = Money.zero(sheet.currencyCode());
        for (String code : accounts.keySet()) {
            total = total.plus(balance(balances, code, sheet.currencyCode()));
        }
        List<Point> series = accounts.entrySet().stream()
                .map(e -> new Point(e.getValue(), balance(balances, e.getKey(), sheet.currencyCode()).amount()))
                .toList();
        return new Widget(DashboardWidget.CASH_BALANCE, total.amount(), total.currency(), accounts.size(), series,
                List.of());
    }

    private static Money balance(Map<String, BigDecimal> balances, String code, String currency) {
        return Money.of(balances.getOrDefault(code, BigDecimal.ZERO), currency);
    }

    /** Flujo neto proyectado en el horizonte por defecto de tesorería. */
    private Widget cashFlow() {
        CashFlowResponse flow = cashFlow.project(CompanyContext.current(), null, null, null, null, true);
        List<Point> series = flow.periods().stream()
                .map(p -> new Point(p.overdue() ? OVERDUE_LABEL : p.start().toString(), p.net().amount()))
                .toList();
        Map<String, Item> documents = new LinkedHashMap<>();
        for (CashFlowResponse.Item item : flow.items()) {
            if (item.amount() == null) {
                continue;
            }
            boolean inflow = CashFlowService.RECEIVABLE.equals(item.kind());
            BigDecimal value = inflow ? item.amount().amount() : item.amount().amount().negate();
            Item next = new Item(item.documentId(), item.document() + SEPARATOR + item.partnerName(), value,
                    inflow ? ErpLinks.receivable(item.documentId()) : ErpLinks.PAYABLES);
            documents.merge(item.kind() + item.documentId(), next,
                    (a, b) -> new Item(a.id(), a.label(), a.value().add(b.value()), a.link()));
        }
        return new Widget(DashboardWidget.CASH_FLOW, flow.netFlow().amount(), flow.currency(), documents.size(),
                series, documents.values().stream().limit(topItems).toList());
    }

    private Widget receivable(DashboardWidget code, ReportMoney value, int count, List<Point> series,
                              List<ArKpiDocument> documents) {
        List<Item> items = documents.stream().limit(topItems)
                .map(d -> new Item(d.id(), d.documentNumber() + SEPARATOR + d.partnerName(), d.balance().amount(),
                        ErpLinks.receivable(d.id())))
                .toList();
        return new Widget(code, value.amount(), value.currency(), count, series, items);
    }

    private static List<ArKpiDocument> overdue(ArKpiReport ar) {
        return ar.documents().stream().filter(d -> d.status() == ReceivableReportStatus.OVERDUE).toList();
    }

    private static Comparator<ArKpiDocument> byBalance() {
        return Comparator.comparing((ArKpiDocument d) -> d.balance().amount()).reversed()
                .thenComparing(ArKpiDocument::id);
    }
}
