package com.valeerp.reports;

import com.valeerp.kernel.Money;

import java.time.LocalDate;
import java.util.List;

public interface SalesReportSource {

    record Line(Long productId, int units, Money amount) {
    }

    record Document(LocalDate date, Money amount, List<Line> lines) {
    }

    /** Ventas emitidas en [from, toExclusive). */
    List<Document> issuedSales(LocalDate from, LocalDate toExclusive);

    /** Devoluciones confirmadas en [from, toExclusive). */
    List<Document> confirmedReturns(LocalDate from, LocalDate toExclusive);
}
