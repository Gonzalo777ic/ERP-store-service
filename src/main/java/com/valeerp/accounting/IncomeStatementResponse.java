package com.valeerp.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record IncomeStatementResponse(
        Long companyId,
        String currencyCode,
        Range current,
        Range previous,
        List<Line> income,
        List<Line> expenses,
        Comparison totalIncome,
        Comparison totalExpenses,
        Comparison netIncome
) {

    public record Range(Long periodId, String code, LocalDate fromDate, LocalDate toDate) {
    }

    public record Line(String accountCode, String accountName, Comparison amounts) {
    }

    public record Comparison(BigDecimal current, BigDecimal previous, BigDecimal variance,
                             BigDecimal variancePercent) {
    }
}
