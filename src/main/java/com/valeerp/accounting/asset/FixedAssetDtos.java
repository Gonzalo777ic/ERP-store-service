package com.valeerp.accounting.asset;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public final class FixedAssetDtos {

    private FixedAssetDtos() {
    }

    public record AssetRequest(Long companyId, String code, String name, LocalDate acquisitionDate,
                               LocalDate depreciationStart, BigDecimal cost, BigDecimal residualValue,
                               Integer usefulLifeMonths, String assetAccountCode, String accumulatedAccountCode,
                               String expenseAccountCode, Long costCenterId) {
    }

    public record ChargeView(Long id, LocalDate date, BigDecimal amount, Long journalEntryId) {
    }

    public record AssetView(Long id, String code, String name, LocalDate acquisitionDate,
                            LocalDate depreciationStart, BigDecimal cost, BigDecimal residualValue,
                            int usefulLifeMonths, BigDecimal monthlyDepreciation,
                            BigDecimal accumulatedDepreciation, BigDecimal bookValue, String nextMonth,
                            FixedAssetStatus status, LedgerAccount.Ref assetAccount,
                            LedgerAccount.Ref accumulatedAccount, LedgerAccount.Ref expenseAccount,
                            Long costCenterId, String currency, List<ChargeView> charges) {

        static AssetView from(FixedAsset asset) {
            YearMonth next = asset.nextMonth();
            return new AssetView(asset.getId(), asset.getCode(), asset.getName(), asset.getAcquisitionDate(),
                    asset.getDepreciationStart(), asset.cost().amount(), asset.residual().amount(),
                    asset.getUsefulLifeMonths(), asset.monthlyDepreciation().amount(),
                    asset.accumulated().amount(), asset.bookValue().amount(),
                    next == null ? null : next.toString(), asset.getStatus(),
                    asset.getAssetAccount().ref(), asset.getAccumulatedAccount().ref(),
                    asset.getExpenseAccount().ref(), asset.getCostCenterId(), AccountingPolicy.currency(),
                    asset.getCharges().stream().map(charge -> new ChargeView(charge.getId(),
                            charge.getChargeDate(), charge.amount().amount(), charge.getJournalEntryId())).toList());
        }
    }

    public record RunRequest(Long companyId, String month) {
    }

    public record RunResult(String month, int charges, BigDecimal total, String currency) {
    }
}
