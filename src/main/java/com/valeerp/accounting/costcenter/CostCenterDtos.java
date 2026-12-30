package com.valeerp.accounting.costcenter;

import com.valeerp.accounting.LedgerAccount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class CostCenterDtos {

    private CostCenterDtos() {
    }

    public record CenterRequest(Long companyId, String code, String name) {
    }

    public record CenterView(Long id, String code, String name,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static CenterView from(CostCenter center) {
            return new CenterView(center.getId(), center.getCode(), center.getName(),
                center.getCreatedAt(), center.getCreatedBy(), center.getUpdatedAt(), center.getUpdatedBy());
        }
    }

    public record Share(Long costCenterId, BigDecimal percent) {
    }

    public record RuleRequest(Long companyId, String accountCode, List<Share> shares) {
    }

    public record RuleView(Long id, LedgerAccount.Ref account, List<Share> shares,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {
        static RuleView from(AllocationRule rule) {
            return new RuleView(rule.getId(), rule.getAccount().ref(), rule.getShares().stream()
                    .map(share -> new Share(share.costCenterId(), share.percent())).toList(),
                    rule.getCreatedAt(), rule.getCreatedBy(), rule.getUpdatedAt(), rule.getUpdatedBy());
        }
    }

    public record ResultLine(Long costCenterId, String label, BigDecimal income, BigDecimal expense,
                             BigDecimal result) {
    }

    public record ResultReport(LocalDate fromDate, LocalDate toDate, String currency, List<ResultLine> lines,
                               BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal totalResult) {
    }
}
