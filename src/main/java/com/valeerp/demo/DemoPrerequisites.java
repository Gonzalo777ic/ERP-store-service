package com.valeerp.demo;

import com.valeerp.accounting.AccountingPeriod;
import com.valeerp.accounting.AccountingPeriodCreateRequest;
import com.valeerp.accounting.AccountingPeriodService;
import com.valeerp.accounting.ChartAccount;
import com.valeerp.accounting.ChartAccountCreateRequest;
import com.valeerp.accounting.ChartAccountRepository;
import com.valeerp.accounting.ChartAccountService;
import com.valeerp.accounting.JournalKind;
import com.valeerp.accounting.JournalService;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.accounting.posting.PaymentMethodAccountService;
import com.valeerp.accounting.posting.PostingConfigService;
import com.valeerp.accounting.posting.PostingConfigService.AccountChange;
import com.valeerp.accounting.posting.PostingConfigService.ConfigRequest;
import com.valeerp.accounting.posting.PostingConfigService.KindChange;
import com.valeerp.accounting.posting.PostingKind;
import com.valeerp.accounting.posting.PostingRole;
import com.valeerp.demo.DemoScenarioData.Group;
import com.valeerp.demo.DemoScenarioData.Method;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.sales.SalesPolicy;
import com.valeerp.sales.TaxKind;
import com.valeerp.sales.TaxRateRequest;
import com.valeerp.sales.TaxRateService;
import com.valeerp.store.service.model.TaxRate;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodCreateRequest;
import com.valeerp.treasury.PaymentMethodKind;
import com.valeerp.treasury.PaymentMethodService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Impuesto, contabilidad y métodos de pago que inventario y las ventas de demostración necesitan. */
@Component
@ConditionalOnProperty(name = CommercialDemoSeeder.ENABLED, havingValue = "true")
class DemoPrerequisites {

    private final TaxRateService taxRates;
    private final ChartAccountService chart;
    private final ChartAccountRepository chartRepository;
    private final JournalService journals;
    private final PostingConfigService posting;
    private final PaymentMethodAccountService methodAccounts;
    private final PaymentMethodService paymentMethods;
    private final AccountingPeriodService periods;
    private final TimeProvider timeProvider;

    DemoPrerequisites(TaxRateService taxRates, ChartAccountService chart, ChartAccountRepository chartRepository,
                      JournalService journals, PostingConfigService posting,
                      PaymentMethodAccountService methodAccounts, PaymentMethodService paymentMethods,
                      AccountingPeriodService periods, TimeProvider timeProvider) {
        this.taxRates = taxRates;
        this.chart = chart;
        this.chartRepository = chartRepository;
        this.journals = journals;
        this.posting = posting;
        this.methodAccounts = methodAccounts;
        this.paymentMethods = paymentMethods;
        this.periods = periods;
        this.timeProvider = timeProvider;
    }

    @Transactional
    public Setup ensure(Long companyId) {
        Long taxRateId = taxRate();
        ensurePeriod(companyId);
        Map<PostingRole, LedgerAccount> accounts = posting.accounts(companyId);
        ensureChart(companyId, accounts);
        for (JournalKind kind : JournalKind.values()) {
            journals.ensureJournal(companyId, kind);
        }
        posting.update(companyId, new ConfigRequest(
                Arrays.stream(PostingKind.values()).map(kind -> new KindChange(kind, true)).toList(),
                accounts.entrySet().stream()
                        .map(entry -> new AccountChange(entry.getKey(), entry.getValue().code())).toList()));

        Map<String, Long> methods = new HashMap<>();
        for (Method method : DemoScenarioData.METHODS) {
            methods.put(method.code(), paymentMethod(method));
        }
        Set<Long> configured = methodAccounts.list(companyId).stream()
                .filter(PaymentMethodAccountService.MethodAccountView::configured)
                .map(PaymentMethodAccountService.MethodAccountView::paymentMethodId)
                .collect(Collectors.toSet());
        for (Method method : DemoScenarioData.METHODS) {
            Long id = methods.get(method.code());
            if (!configured.contains(id)) {
                PostingRole role = method.kind() == PaymentMethodKind.CASH ? PostingRole.CASH : PostingRole.BANK;
                methodAccounts.assign(companyId, id, accounts.get(role).code());
            }
        }
        return new Setup(taxRateId, Map.copyOf(methods));
    }

    /** Misma selección que inventario: nombre o tipo IGV, prefiriendo el nombre exacto. */
    private Long taxRate() {
        String code = SalesPolicy.DEFAULT_TAX_CATALOG_CODE;
        return taxRates.listActive().stream()
                .filter(rate -> !rate.isRetired() && rate.getRate() != null
                        && (code.equalsIgnoreCase(rate.getName())
                        || (rate.getKind() != null && code.equalsIgnoreCase(rate.getKind().name()))))
                .min(Comparator.comparing((TaxRate rate) -> !code.equalsIgnoreCase(rate.getName()))
                        .thenComparing(TaxRate::getId))
                .orElseGet(() -> taxRates.create(new TaxRateRequest(code, TaxKind.IGV.name(),
                        DemoScenarioData.IGV_RATE)))
                .getId();
    }

    private void ensurePeriod(Long companyId) {
        LocalDate today = LocalDate.ofInstant(timeProvider.now(), SalesPolicy.BUSINESS_ZONE);
        List<AccountingPeriod> existing = periods.list(companyId);
        Optional<AccountingPeriod> current = existing.stream().filter(period -> period.contains(today)).findAny();
        if (current.isPresent()) {
            current.get().assertOpenFor(today);
            return;
        }
        YearMonth month = YearMonth.from(today);
        LocalDate start = month.atDay(1);
        LocalDate end = month.atEndOfMonth();
        for (AccountingPeriod period : existing) {
            if (period.getEndDate().isBefore(today) && !period.getEndDate().isBefore(start)) {
                start = period.getEndDate().plusDays(1);
            }
            if (period.getStartDate().isAfter(today) && !period.getStartDate().isAfter(end)) {
                end = period.getStartDate().minusDays(1);
            }
        }
        periods.open(new AccountingPeriodCreateRequest(companyId, DemoScenarioData.PERIOD_PREFIX + month,
                start, end));
    }

    private void ensureChart(Long companyId, Map<PostingRole, LedgerAccount> accounts) {
        Map<String, ChartAccount> byCode = new HashMap<>();
        for (ChartAccount account : chartRepository.findByCompanyIdOrderByCodeAsc(companyId)) {
            byCode.put(account.getCode(), account);
        }
        List<LedgerAccount> missing = new ArrayList<>();
        for (PostingRole role : PostingRole.values()) {
            LedgerAccount account = accounts.get(role);
            String code = account.code().trim().toUpperCase();
            if (!byCode.containsKey(code) && missing.stream().noneMatch(other -> other.code().equalsIgnoreCase(code))) {
                missing.add(account);
            }
        }
        for (LedgerAccount account : missing) {
            Long parentId = groupOf(companyId, account, byCode);
            chart.create(new ChartAccountCreateRequest(companyId, account.code(), account.name(),
                    account.accountClass().name(), true, parentId));
        }
    }

    private Long groupOf(Long companyId, LedgerAccount account, Map<String, ChartAccount> byCode) {
        for (Group group : DemoScenarioData.ACCOUNT_GROUPS) {
            if (!account.code().startsWith(group.code()) || account.code().equals(group.code())
                    || account.accountClass() != group.accountClass()) {
                continue;
            }
            ChartAccount parent = byCode.computeIfAbsent(group.code(), code -> chart.create(
                    new ChartAccountCreateRequest(companyId, code, group.name(), group.accountClass().name(),
                            false, null)));
            return parent.isAllowsPosting() ? null : parent.getId();
        }
        return null;
    }

    private Long paymentMethod(Method method) {
        for (PaymentMethod existing : paymentMethods.list()) {
            if (method.code().equals(existing.getCode())) {
                return existing.getId();
            }
        }
        return paymentMethods.create(new PaymentMethodCreateRequest(method.code(), method.name(),
                method.kind().name(), method.requiresReference())).getId();
    }

    record Setup(Long taxRateId, Map<String, Long> paymentMethods) {
    }
}
