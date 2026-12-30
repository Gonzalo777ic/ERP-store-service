package com.valeerp.accounting.budget;

import com.valeerp.accounting.LedgerAccount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class BudgetDtos {

    private BudgetDtos() {
    }

    public record LineRequest(String accountCode, Long costCenterId, BigDecimal amount) {
    }

    public record BudgetRequest(Long companyId, Long periodId, String name, List<LineRequest> lines) {
    }

    public record BudgetSummary(Long id, String name, Long periodId, String periodCode, int lineCount,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
    }

    /** {@code variance} es positivo cuando el resultado real favorece a la empresa. */
    public record Execution(BigDecimal budgeted, BigDecimal actual, BigDecimal variance,
                            BigDecimal executionPercent) {
    }

    public record LineView(LedgerAccount.Ref account, Long costCenterId, String costCenterLabel,
                           Execution execution) {
    }

    public record BudgetReport(Long id, String name, Long periodId, String periodCode, LocalDate fromDate,
                               LocalDate toDate, String currency, List<LineView> lines,
                               Execution income, Execution expenses, Execution result,
                               java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
    }
}
