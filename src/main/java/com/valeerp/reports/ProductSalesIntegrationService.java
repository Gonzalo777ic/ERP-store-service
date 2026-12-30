package com.valeerp.reports;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.reports.SalesReportSource.Document;
import com.valeerp.reports.SalesReportSource.Line;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ventas netas por producto para otros contextos. */
@Service
public class ProductSalesIntegrationService {

    public record ProductSales(Long productId, int units, BigDecimal amount, String currency) {
    }

    private final SalesReportSource source;

    public ProductSalesIntegrationService(SalesReportSource source) {
        this.source = source;
    }

    public List<ProductSales> netSales(LocalDate from, LocalDate toExclusive) {
        if (!from.isBefore(toExclusive)) {
            throw new DomainException("El periodo de ventas no es válido");
        }
        Map<Long, Totals> totals = new LinkedHashMap<>();
        accumulate(totals, source.issuedSales(from, toExclusive), 1);
        accumulate(totals, source.confirmedReturns(from, toExclusive), -1);
        return totals.entrySet().stream()
                .map(entry -> new ProductSales(entry.getKey(), entry.getValue().units,
                        entry.getValue().amount.amount(), entry.getValue().amount.currency()))
                .toList();
    }

    private static void accumulate(Map<Long, Totals> totals, List<Document> documents, int sign) {
        for (Document document : documents) {
            for (Line line : document.lines()) {
                if (line.productId() == null) {
                    continue;
                }
                Totals product = totals.computeIfAbsent(line.productId(), ignored -> new Totals());
                product.units += sign * line.units();
                product.amount = sign > 0 ? product.amount.plus(line.amount()) : product.amount.minus(line.amount());
            }
        }
    }

    private static final class Totals {
        private int units;
        private Money amount = ReportPolicy.zero();
    }
}
