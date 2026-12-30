package com.valeerp.accounting.budget;

import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPeriod;
import com.valeerp.accounting.AccountingPeriodService;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.JournalEntry;
import com.valeerp.accounting.JournalEntryLine;
import com.valeerp.accounting.JournalEntryRepository;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.LedgerAccountCatalog;
import com.valeerp.accounting.budget.BudgetDtos.BudgetReport;
import com.valeerp.accounting.budget.BudgetDtos.BudgetRequest;
import com.valeerp.accounting.budget.BudgetDtos.BudgetSummary;
import com.valeerp.accounting.budget.BudgetDtos.Execution;
import com.valeerp.accounting.budget.BudgetDtos.LineRequest;
import com.valeerp.accounting.budget.BudgetDtos.LineView;
import com.valeerp.accounting.costcenter.CostCenterService;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class BudgetService {

    private static final String ALL_CENTERS = "Todos";

    private final BudgetRepository budgetRepository;
    private final AccountingPeriodService periodService;
    private final JournalEntryRepository entryRepository;
    private final LedgerAccountCatalog catalog;
    private final CostCenterService costCenterService;
    private final TimeProvider timeProvider;

    public BudgetService(BudgetRepository budgetRepository,
                         AccountingPeriodService periodService,
                         JournalEntryRepository entryRepository,
                         LedgerAccountCatalog catalog,
                         CostCenterService costCenterService,
                         TimeProvider timeProvider) {
        this.budgetRepository = budgetRepository;
        this.periodService = periodService;
        this.entryRepository = entryRepository;
        this.catalog = catalog;
        this.costCenterService = costCenterService;
        this.timeProvider = timeProvider;
    }

    public List<BudgetSummary> list(Long companyId) {
        Map<Long, String> periods = new HashMap<>();
        for (AccountingPeriod period : periodService.list(companyId)) {
            periods.put(period.getId(), period.getCode());
        }
        return budgetRepository.findByCompanyIdOrderByIdDesc(companyId).stream()
                .map(budget -> new BudgetSummary(budget.getId(), budget.getName(), budget.getPeriodId(),
                        periods.get(budget.getPeriodId()), budget.getLines().size(),
                        budget.getCreatedAt(), budget.getCreatedBy(), budget.getUpdatedAt(), budget.getUpdatedBy()))
                .toList();
    }

    @Transactional
    public Long create(BudgetRequest request) {
        AccountingPolicy.requireCompany(request.companyId());
        if (request.periodId() == null) {
            throw new DomainException("El presupuesto exige un periodo");
        }
        AccountingPeriod period = periodService.require(request.periodId());
        if (!period.getCompanyId().equals(request.companyId())) {
            throw new DomainException("El periodo pertenece a otra compañía");
        }
        Budget budget = Budget.plan(request.companyId(), period.getId(), request.name(),
                lines(request.companyId(), request.lines()));
        return budgetRepository.save(budget).getId();
    }

    @Transactional
    public Long update(Long id, BudgetRequest request) {
        Budget budget = require(id);
        budget.revise(request.name(), lines(budget.getCompanyId(), request.lines()));
        return budgetRepository.save(budget).getId();
    }

    @Transactional
    public void retire(Long id) {
        Budget budget = require(id);
        budget.retire(Actors.currentActor(), timeProvider.now());
        budgetRepository.save(budget);
    }

    public BudgetReport report(Long id) {
        Budget budget = require(id);
        AccountingPeriod period = periodService.require(budget.getPeriodId());
        Map<String, Money> actuals = new HashMap<>();
        for (JournalEntry entry : entryRepository.findPostedBetween(
                budget.getCompanyId(), period.getStartDate(), period.getEndDate())) {
            for (JournalEntryLine line : entry.getLines()) {
                if (!AccountingPolicy.isResult(line.getAccountClass())) {
                    continue;
                }
                Money amount = AccountingPolicy.naturalBalance(line.getAccountClass(), line.debit(), line.credit());
                actuals.merge(line.getAccountCode() + "|" + null, amount, Money::plus);
                if (line.getCostCenterId() != null) {
                    actuals.merge(line.getAccountCode() + "|" + line.getCostCenterId(), amount, Money::plus);
                }
            }
        }
        Map<Long, String> labels = costCenterService.labels(budget.getCompanyId());
        List<LineView> views = new ArrayList<>();
        Money[] income = {AccountingPolicy.zero(), AccountingPolicy.zero()};
        Money[] expense = {AccountingPolicy.zero(), AccountingPolicy.zero()};
        for (BudgetLine line : budget.getLines()) {
            boolean isIncome = line.account().accountClass() == AccountClass.INCOME;
            Money actual = actuals.getOrDefault(line.key(), AccountingPolicy.zero());
            Money[] totals = isIncome ? income : expense;
            totals[0] = totals[0].plus(line.amount());
            totals[1] = totals[1].plus(actual);
            String label = line.costCenterId() == null ? ALL_CENTERS : labels.get(line.costCenterId());
            views.add(new LineView(line.account().ref(), line.costCenterId(), label,
                    execution(line.amount(), actual, isIncome)));
        }
        return new BudgetReport(budget.getId(), budget.getName(), period.getId(), period.getCode(),
                period.getStartDate(), period.getEndDate(), AccountingPolicy.currency(), views,
                execution(income[0], income[1], true),
                execution(expense[0], expense[1], false),
                execution(income[0].minus(expense[0]), income[1].minus(expense[1]), true),
                budget.getCreatedAt(), budget.getCreatedBy(), budget.getUpdatedAt(), budget.getUpdatedBy());
    }

    static Execution execution(Money budgeted, Money actual, boolean higherIsBetter) {
        Money variance = higherIsBetter ? actual.minus(budgeted) : budgeted.minus(actual);
        return new Execution(budgeted.amount(), actual.amount(), variance.amount(),
                AccountingPolicy.percentOf(actual, budgeted));
    }

    private Budget require(Long id) {
        return budgetRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE,
                        "Presupuesto no encontrado"));
    }

    private List<BudgetLine> lines(Long companyId, List<LineRequest> requested) {
        if (requested == null) {
            return List.of();
        }
        Map<String, LedgerAccount.Ref> accounts = catalog.index(companyId);
        List<BudgetLine> lines = new ArrayList<>();
        for (LineRequest line : requested) {
            LedgerAccount.Ref ref = line.accountCode() == null ? null : accounts.get(line.accountCode().trim());
            if (ref == null) {
                throw new DomainException("Cuenta contable no encontrada: " + line.accountCode());
            }
            lines.add(BudgetLine.of(LedgerAccount.of(ref.code(), ref.name(), ref.accountClass()),
                    costCenterService.optional(companyId, line.costCenterId()),
                    AccountingPolicy.money(line.amount())));
        }
        return lines;
    }
}
