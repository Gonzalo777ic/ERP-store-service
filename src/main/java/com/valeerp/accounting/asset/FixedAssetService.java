package com.valeerp.accounting.asset;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.Journal;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryDraftRequest;
import com.valeerp.accounting.JournalEntryLineDraft;
import com.valeerp.accounting.JournalEntryService;
import com.valeerp.accounting.JournalService;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.accounting.asset.FixedAssetDtos.AssetRequest;
import com.valeerp.accounting.asset.FixedAssetDtos.AssetView;
import com.valeerp.accounting.asset.FixedAssetDtos.RunRequest;
import com.valeerp.accounting.asset.FixedAssetDtos.RunResult;
import com.valeerp.accounting.costcenter.CostCenterService;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class FixedAssetService {

    private final FixedAssetRepository assetRepository;
    private final LedgerAccountCatalog catalog;
    private final CostCenterService costCenterService;
    private final JournalService journalService;
    private final JournalEntryService entryService;

    public FixedAssetService(FixedAssetRepository assetRepository,
                             LedgerAccountCatalog catalog,
                             CostCenterService costCenterService,
                             JournalService journalService,
                             JournalEntryService entryService) {
        this.assetRepository = assetRepository;
        this.catalog = catalog;
        this.costCenterService = costCenterService;
        this.journalService = journalService;
        this.entryService = entryService;
    }

    public List<AssetView> list(Long companyId) {
        return assetRepository.findByCompanyIdOrderByCodeAsc(AccountingPolicy.requireCompany(companyId)).stream()
                .map(AssetView::from).toList();
    }

    @Transactional
    public AssetView register(AssetRequest request) {
        Long companyId = AccountingPolicy.requireCompany(request.companyId());
        String code = AccountingPolicy.requireCode(request.code(), "El código del activo");
        if (assetRepository.existsByCompanyIdAndCodeAndStatusNot(companyId, code, FixedAssetStatus.DISPOSED)) {
            throw new DomainException("Ya existe un activo con código " + code);
        }
        FixedAsset asset = FixedAsset.register(companyId, code, request.name(), request.acquisitionDate(),
                request.depreciationStart(), AccountingPolicy.money(request.cost()),
                AccountingPolicy.money(request.residualValue()),
                request.usefulLifeMonths() == null ? 0 : request.usefulLifeMonths(),
                catalog.require(companyId, request.assetAccountCode()),
                catalog.require(companyId, request.accumulatedAccountCode()),
                catalog.require(companyId, request.expenseAccountCode()),
                costCenterService.optional(companyId, request.costCenterId()));
        return AssetView.from(assetRepository.save(asset));
    }

    @Transactional
    public AssetView dispose(Long id) {
        FixedAsset asset = assetRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE,
                        "Activo fijo no encontrado"));
        asset.dispose();
        return AssetView.from(assetRepository.save(asset));
    }

    /** Contabiliza todos los cargos pendientes hasta el mes indicado. */
    @Transactional
    public RunResult depreciate(RunRequest request) {
        Long companyId = AccountingPolicy.requireCompany(request.companyId());
        YearMonth target = parseMonth(request.month());
        List<FixedAsset> assets = assetRepository.findByCompanyIdAndStatusOrderByCodeAsc(
                companyId, FixedAssetStatus.ACTIVE);
        Journal journal = null;
        int count = 0;
        Money total = AccountingPolicy.zero();
        for (FixedAsset asset : assets) {
            YearMonth month = asset.nextMonth();
            while (month != null && !month.isAfter(target)) {
                if (journal == null) {
                    journal = journalService.ensureMiscJournal(companyId);
                }
                Money amount = asset.nextCharge();
                JournalEntry entry = entryService.proposeAndPost(draft(asset, journal, month, amount));
                asset.recordCharge(month, amount, entry.getId());
                total = total.plus(amount);
                count++;
                month = asset.nextMonth();
            }
            assetRepository.save(asset);
        }
        return new RunResult(target.toString(), count, total.amount(), AccountingPolicy.currency());
    }

    private static JournalEntryDraftRequest draft(FixedAsset asset, Journal journal, YearMonth month, Money amount) {
        String concept = "Depreciación " + asset.getCode() + " " + asset.getName() + " " + month;
        return new JournalEntryDraftRequest(
                asset.getCompanyId(),
                journal.getId(),
                month.atEndOfMonth(),
                concept,
                AccountingPolicy.DEPRECIATION_REFERENCE_PREFIX + asset.getId() + "-" + month,
                AccountingPolicy.currency(),
                List.of(
                        JournalEntryLineDraft.debit(asset.getExpenseAccount(), amount.amount(), null,
                                asset.getCostCenterId()),
                        JournalEntryLineDraft.credit(asset.getAccumulatedAccount(), amount.amount(), null, null)));
    }

    private static YearMonth parseMonth(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El mes de depreciación es obligatorio");
        }
        try {
            return YearMonth.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new DomainException("Mes inválido: " + raw);
        }
    }
}
