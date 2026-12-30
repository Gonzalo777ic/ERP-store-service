package com.valeerp.accounting.costcenter;

import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryLine;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.accounting.costcenter.CostCenterDtos.CenterRequest;
import com.valeerp.accounting.costcenter.CostCenterDtos.ResultLine;
import com.valeerp.accounting.costcenter.CostCenterDtos.ResultReport;
import com.valeerp.accounting.costcenter.CostCenterDtos.RuleRequest;
import com.valeerp.accounting.costcenter.CostCenterDtos.Share;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class CostCenterService {

    private static final String UNASSIGNED = "Sin asignar";

    private final CostCenterRepository centerRepository;
    private final AllocationRuleRepository ruleRepository;
    private final JournalEntryRepository entryRepository;
    private final LedgerAccountCatalog catalog;
    private final TimeProvider timeProvider;

    public CostCenterService(CostCenterRepository centerRepository,
                             AllocationRuleRepository ruleRepository,
                             JournalEntryRepository entryRepository,
                             LedgerAccountCatalog catalog,
                             TimeProvider timeProvider) {
        this.centerRepository = centerRepository;
        this.ruleRepository = ruleRepository;
        this.entryRepository = entryRepository;
        this.catalog = catalog;
        this.timeProvider = timeProvider;
    }

    public List<CostCenter> list(Long companyId) {
        return centerRepository.findByCompanyIdOrderByCodeAsc(AccountingPolicy.requireCompany(companyId));
    }

    public CostCenter require(Long id) {
        return centerRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE,
                        "Centro de costo no encontrado"));
    }

    /** Valida un centro opcional y devuelve su id. */
    public Long optional(Long companyId, Long id) {
        if (id == null) {
            return null;
        }
        if (!require(id).getCompanyId().equals(companyId)) {
            throw new DomainException("El centro de costo pertenece a otra compañía");
        }
        return id;
    }

    public Map<Long, String> labels(Long companyId) {
        Map<Long, String> labels = new HashMap<>();
        for (Object[] row : centerRepository.findLabelsIncludingRetired(companyId)) {
            labels.put(((Number) row[0]).longValue(), row[1] + " — " + row[2]);
        }
        return labels;
    }

    @Transactional
    public CostCenter create(CenterRequest request) {
        CostCenter center = CostCenter.open(request.companyId(), request.code(), request.name());
        ensureCodeAvailable(center.getCompanyId(), center.getCode(), null);
        return centerRepository.save(center);
    }

    @Transactional
    public CostCenter update(Long id, CenterRequest request) {
        CostCenter center = require(id);
        String code = AccountingPolicy.requireCode(request.code(), "El código del centro de costo");
        ensureCodeAvailable(center.getCompanyId(), code, id);
        center.rename(code, request.name());
        return centerRepository.save(center);
    }

    @Transactional
    public void retire(Long id) {
        CostCenter center = require(id);
        for (AllocationRule rule : ruleRepository.findByCompanyIdOrderByAccount_CodeAsc(center.getCompanyId())) {
            if (rule.uses(id)) {
                throw new DomainException("El centro se usa en la distribución de " + rule.getAccount().code());
            }
        }
        if (centerRepository.countActiveUsages(id) > 0) {
            throw new DomainException("El centro se usa en activos fijos o asientos recurrentes vigentes");
        }
        center.retire(Actors.currentActor(), timeProvider.now());
        centerRepository.save(center);
    }

    public List<AllocationRule> rules(Long companyId) {
        return ruleRepository.findByCompanyIdOrderByAccount_CodeAsc(AccountingPolicy.requireCompany(companyId));
    }

    @Transactional
    public AllocationRule createRule(RuleRequest request) {
        LedgerAccount account = catalog.require(request.companyId(), request.accountCode());
        if (ruleRepository.findByCompanyIdAndAccount_Code(request.companyId(), account.code()).isPresent()) {
            throw new DomainException("La cuenta " + account.code() + " ya tiene una distribución");
        }
        return ruleRepository.save(AllocationRule.define(request.companyId(), account,
                shares(request.companyId(), request.shares())));
    }

    @Transactional
    public AllocationRule updateRule(Long id, RuleRequest request) {
        AllocationRule rule = requireRule(id);
        rule.redistribute(shares(rule.getCompanyId(), request.shares()));
        return ruleRepository.save(rule);
    }

    @Transactional
    public void retireRule(Long id) {
        AllocationRule rule = requireRule(id);
        rule.retire(Actors.currentActor(), timeProvider.now());
        ruleRepository.save(rule);
    }

    public ResultReport results(Long companyId, LocalDate fromDate, LocalDate toDate) {
        AccountingPolicy.requireCompany(companyId);
        AccountingPolicy.requireDate(fromDate, "La fecha de inicio");
        AccountingPolicy.requireDate(toDate, "La fecha de fin");
        if (toDate.isBefore(fromDate)) {
            throw new DomainException("La fecha fin no puede ser anterior al inicio");
        }
        Map<Long, Money[]> totals = new LinkedHashMap<>();
        for (JournalEntry entry : entryRepository.findPostedBetween(companyId, fromDate, toDate)) {
            for (JournalEntryLine line : entry.getLines()) {
                AccountClass type = line.getAccountClass();
                if (!AccountingPolicy.isResult(type)) {
                    continue;
                }
                Money[] sums = totals.computeIfAbsent(line.getCostCenterId(),
                        key -> new Money[]{AccountingPolicy.zero(), AccountingPolicy.zero()});
                int slot = type == AccountClass.INCOME ? 0 : 1;
                sums[slot] = sums[slot].plus(AccountingPolicy.naturalBalance(type, line.debit(), line.credit()));
            }
        }
        Map<Long, String> labels = labels(companyId);
        List<ResultLine> lines = new ArrayList<>();
        Money income = AccountingPolicy.zero();
        Money expense = AccountingPolicy.zero();
        for (Map.Entry<Long, Money[]> item : totals.entrySet()) {
            Money in = item.getValue()[0];
            Money out = item.getValue()[1];
            income = income.plus(in);
            expense = expense.plus(out);
            String label = item.getKey() == null ? UNASSIGNED : labels.getOrDefault(item.getKey(), UNASSIGNED);
            lines.add(new ResultLine(item.getKey(), label, in.amount(), out.amount(), in.minus(out).amount()));
        }
        lines.sort(Comparator.comparing((ResultLine line) -> line.costCenterId() == null)
                .thenComparing(ResultLine::label));
        return new ResultReport(fromDate, toDate, AccountingPolicy.currency(), lines,
                income.amount(), expense.amount(), income.minus(expense).amount());
    }

    private AllocationRule requireRule(Long id) {
        return ruleRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE,
                        "Distribución no encontrada"));
    }

    private List<AllocationShare> shares(Long companyId, List<Share> requested) {
        if (requested == null) {
            return List.of();
        }
        return requested.stream()
                .map(share -> AllocationShare.of(optional(companyId, share.costCenterId()), share.percent()))
                .toList();
    }

    private void ensureCodeAvailable(Long companyId, String code, Long excludingId) {
        centerRepository.findByCompanyIdAndCode(companyId, code).ifPresent(existing -> {
            if (!existing.getId().equals(excludingId)) {
                throw new DomainException("Ya existe un centro de costo con código " + code);
            }
        });
    }
}
