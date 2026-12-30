package com.valeerp.reports;

import com.valeerp.kernel.Money;
import com.valeerp.reports.InventoryReportSource.ProductReference;
import com.valeerp.reports.ReportDtos.ReportMoney;
import com.valeerp.reports.ReportDtos.SalesKpiPoint;
import com.valeerp.reports.ReportDtos.SalesKpiReport;
import com.valeerp.reports.ReportDtos.TopProduct;
import com.valeerp.reports.SalesReportSource.Document;
import com.valeerp.reports.SalesReportSource.Line;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ventas netas = ventas emitidas menos devoluciones confirmadas del mismo periodo. */
@Service
public class SalesReportService {

    private final SalesReportSource salesSource;
    private final InventoryReportSource inventorySource;
    private final Clock clock;

    public SalesReportService(SalesReportSource salesSource, InventoryReportSource inventorySource, Clock clock) {
        this.salesSource = salesSource;
        this.inventorySource = inventorySource;
        this.clock = clock;
    }

    public record MonthTotals(Money netSales, int orderCount) {
    }

    public MonthTotals currentMonth() {
        YearMonth month = YearMonth.from(ReportPolicy.today(clock));
        return totals(month.atDay(1), month.plusMonths(1).atDay(1));
    }

    public MonthTotals today() {
        LocalDate today = ReportPolicy.today(clock);
        return totals(today, today.plusDays(1));
    }

    private MonthTotals totals(LocalDate from, LocalDate to) {
        Bucket bucket = new Bucket();
        salesSource.issuedSales(from, to).forEach(bucket::addSale);
        salesSource.confirmedReturns(from, to).forEach(bucket::addReturn);
        return new MonthTotals(bucket.net(), bucket.orders);
    }

    /** Serie mensual de la ventana del reporte, sin consultar el catálogo. */
    public List<SalesKpiPoint> trend() {
        YearMonth current = YearMonth.from(ReportPolicy.today(clock));
        YearMonth first = current.minusMonths(ReportPolicy.SALES_WINDOW_MONTHS - 1);
        LocalDate from = first.atDay(1);
        LocalDate to = current.plusMonths(1).atDay(1);
        Map<YearMonth, Bucket> months = new LinkedHashMap<>();
        for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
            months.put(month, new Bucket());
        }
        salesSource.issuedSales(from, to).forEach(sale -> months.get(YearMonth.from(sale.date())).addSale(sale));
        salesSource.confirmedReturns(from, to)
                .forEach(returned -> months.get(YearMonth.from(returned.date())).addReturn(returned));
        return series(months);
    }

    private static List<SalesKpiPoint> series(Map<YearMonth, Bucket> months) {
        List<SalesKpiPoint> series = new ArrayList<>();
        months.forEach((month, bucket) -> series.add(new SalesKpiPoint(
                month.toString(),
                label(month),
                bucket.orders,
                ReportMoney.of(bucket.net()),
                ReportMoney.of(bucket.returns)
        )));
        return series;
    }

    public SalesKpiReport report() {
        YearMonth current = YearMonth.from(ReportPolicy.today(clock));
        YearMonth first = current.minusMonths(ReportPolicy.SALES_WINDOW_MONTHS - 1);
        LocalDate from = first.atDay(1);
        LocalDate to = current.plusMonths(1).atDay(1);

        Map<YearMonth, Bucket> months = new LinkedHashMap<>();
        for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
            months.put(month, new Bucket());
        }
        Bucket total = new Bucket();
        Map<Long, ProductTotals> products = new HashMap<>();

        for (Document sale : salesSource.issuedSales(from, to)) {
            months.get(YearMonth.from(sale.date())).addSale(sale);
            total.addSale(sale);
            for (Line line : sale.lines()) {
                products.computeIfAbsent(line.productId(), ProductTotals::new).add(line.units(), line.amount());
            }
        }
        for (Document returned : salesSource.confirmedReturns(from, to)) {
            months.get(YearMonth.from(returned.date())).addReturn(returned);
            total.addReturn(returned);
            for (Line line : returned.lines()) {
                ProductTotals product = products.get(line.productId());
                if (product != null) {
                    product.subtract(line.units(), line.amount());
                }
            }
        }

        List<SalesKpiPoint> series = series(months);

        return new SalesKpiReport(
                Instant.now(clock),
                "Últimos " + ReportPolicy.SALES_WINDOW_MONTHS + " meses",
                ReportMoney.of(total.net()),
                total.orders,
                ReportMoney.of(ReportPolicy.average(total.net(), total.orders)),
                ReportPolicy.percent(total.returns, total.gross),
                series,
                topProducts(products)
        );
    }

    private List<TopProduct> topProducts(Map<Long, ProductTotals> products) {
        List<ProductTotals> top = products.values().stream()
                .filter(product -> product.net.isPositive())
                .sorted(Comparator.comparing((ProductTotals product) -> product.net.amount()).reversed()
                        .thenComparing(product -> product.productId))
                .limit(ReportPolicy.TOP_PRODUCTS_LIMIT)
                .toList();
        Map<Long, ProductReference> references = inventorySource.productReferences(
                top.stream().map(product -> product.productId).toList());
        return top.stream().map(product -> {
            ProductReference reference = references.get(product.productId);
            return new TopProduct(
                    reference == null ? String.valueOf(product.productId) : reference.sku(),
                    reference == null ? ReportPolicy.UNKNOWN_PRODUCT_PREFIX + product.productId : reference.name(),
                    product.units,
                    ReportMoney.of(product.net)
            );
        }).toList();
    }

    private static String label(YearMonth month) {
        String name = month.getMonth().getDisplayName(TextStyle.SHORT, ReportPolicy.LOCALE);
        return name.substring(0, 1).toUpperCase(ReportPolicy.LOCALE) + name.substring(1) + " " + month.getYear();
    }

    private static final class Bucket {
        private Money gross = ReportPolicy.zero();
        private Money returns = ReportPolicy.zero();
        private int orders;

        private void addSale(Document sale) {
            gross = gross.plus(sale.amount());
            orders++;
        }

        private void addReturn(Document returned) {
            returns = returns.plus(returned.amount());
        }

        private Money net() {
            return gross.minus(returns);
        }
    }

    private static final class ProductTotals {
        private final Long productId;
        private int units;
        private Money net = ReportPolicy.zero();

        private ProductTotals(Long productId) {
            this.productId = productId;
        }

        private void add(int quantity, Money amount) {
            units += quantity;
            net = net.plus(amount);
        }

        private void subtract(int quantity, Money amount) {
            units -= quantity;
            net = net.minus(amount);
        }
    }
}
