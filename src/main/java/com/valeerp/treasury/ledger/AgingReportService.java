package com.valeerp.treasury.ledger;

import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.AccountsPayableRepository;
import com.valeerp.payable.PayableInstallment;
import com.valeerp.payable.PayableInstallmentStatus;
import com.valeerp.payable.PayableStatus;
import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.Installment;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.treasury.CurrencyConversionService;
import com.valeerp.treasury.MoneyDto;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.LedgerReportDtos.Aging;
import com.valeerp.treasury.ledger.LedgerReportDtos.AgingDocument;
import com.valeerp.treasury.ledger.LedgerReportDtos.AgingRow;
import com.valeerp.treasury.ledger.LedgerReportDtos.Option;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Antigüedad de saldos pendientes de CxC o CxP, expresada en moneda base. */
@Service
public class AgingReportService {

    private final CounterpartyDirectory directory;
    private final AccountsReceivableRepository receivableRepository;
    private final AccountsPayableRepository payableRepository;
    private final AdvanceRepository advanceRepository;
    private final CurrencyConversionService conversionService;
    private final TimeProvider timeProvider;

    public AgingReportService(CounterpartyDirectory directory, AccountsReceivableRepository receivableRepository,
                              AccountsPayableRepository payableRepository, AdvanceRepository advanceRepository,
                              CurrencyConversionService conversionService, TimeProvider timeProvider) {
        this.directory = directory;
        this.receivableRepository = receivableRepository;
        this.payableRepository = payableRepository;
        this.advanceRepository = advanceRepository;
        this.conversionService = conversionService;
        this.timeProvider = timeProvider;
    }

    public static List<Option> bucketOptions() {
        return Arrays.stream(TreasuryAgingBucket.values()).map(b -> new Option(b.name(), b.label())).toList();
    }

    @Transactional(readOnly = true)
    public Aging report(Long companyId, CounterpartySide side, LocalDate asOfDate) {
        directory.requireScope(companyId, side);
        LocalDate asOf = asOfDate == null ? TreasuryPolicy.today(timeProvider.now()) : asOfDate;
        String base = TreasuryPolicy.baseCurrency();
        boolean available = directory.hasLedger(companyId, side);
        List<Due> dues = new ArrayList<>();
        if (available) {
            if (side == CounterpartySide.CUSTOMER) {
                collectReceivables(dues);
            } else {
                collectPayables(companyId, dues);
            }
        }
        List<Advance> advances = available
                ? advanceRepository.findByCompanyIdAndSideAndStatus(companyId, side, AdvanceStatus.OPEN) : List.of();

        Set<Long> ids = dues.stream().map(Due::counterpartyId).filter(Objects::nonNull).collect(Collectors.toSet());
        advances.forEach(a -> ids.add(a.getCounterpartyId()));
        Map<Long, String> names = directory.names(side, ids);

        CurrencyConversionService.Converter converter = conversionService.converter();
        Set<String> missing = new TreeSet<>();
        Map<Long, Accumulator> rows = new HashMap<>();
        Accumulator totals = new Accumulator();
        List<AgingDocument> documents = new ArrayList<>();
        dues.sort(Comparator.comparing(Due::dueDate).thenComparing(Due::documentId));
        for (Due due : dues) {
            long days = Math.max(0, ChronoUnit.DAYS.between(due.dueDate(), asOf));
            TreasuryAgingBucket bucket = TreasuryAgingBucket.of(days);
            CurrencyConversionService.Conversion conversion = converter.convert(due.amount(), asOf);
            if (conversion.available()) {
                Money amount = conversion.converted().toMoney();
                rows.computeIfAbsent(due.counterpartyId(), k -> new Accumulator()).add(bucket, amount);
                totals.add(bucket, amount);
            } else {
                missing.add(due.amount().currency());
            }
            documents.add(new AgingDocument(due.documentId(), due.document(), due.counterpartyId(),
                    CounterpartyDirectory.nameOf(side, names, due.counterpartyId()), due.installment(),
                    due.dueDate(), days, bucket.name(), conversion.original(), conversion.converted()));
        }
        for (Advance advance : advances) {
            CurrencyConversionService.Conversion conversion = converter.convert(advance.available(), asOf);
            if (!conversion.available()) {
                missing.add(advance.getCurrencyCode());
                continue;
            }
            Money amount = conversion.converted().toMoney();
            rows.computeIfAbsent(advance.getCounterpartyId(), k -> new Accumulator()).addAdvance(amount);
            totals.addAdvance(amount);
        }
        List<AgingRow> result = rows.entrySet().stream()
                .map(e -> e.getValue().row(e.getKey(), CounterpartyDirectory.nameOf(side, names, e.getKey())))
                .sorted(Comparator.comparing((AgingRow r) -> r.total().amount()).reversed()
                        .thenComparing(AgingRow::counterpartyName))
                .toList();
        return new Aging(companyId, side.name(), asOf, base, available, bucketOptions(), totals.row(null, "Total"),
                result, documents, List.copyOf(missing));
    }

    private void collectReceivables(List<Due> dues) {
        List<AccountsReceivable> open = new ArrayList<>();
        open.addAll(receivableRepository.findWithSaleByStatus(AccountsReceivableStatus.ACTIVE));
        open.addAll(receivableRepository.findWithSaleByStatus(AccountsReceivableStatus.BAD_DEBT));
        for (AccountsReceivable receivable : open) {
            if (!ReceivableDescriptor.isOpen(receivable)) {
                continue;
            }
            Sale sale = receivable.getSale();
            LocalDate fallback = (sale.getDueDate() != null ? sale.getDueDate() : sale.getSaleDate()).toLocalDate();
            List<Slice> slices = receivable.getInstallments().stream()
                    .filter(ReceivableDescriptor::isPending)
                    .sorted(Comparator.comparing(Installment::getDueDate))
                    .map(i -> new Slice(i.getNumber(), i.getDueDate(), i.pendingAmount()))
                    .toList();
            allocate(dues, receivable.getId(), AdvanceService.receivableNumber(receivable), sale.getClientId(),
                    receivable.balance(), fallback, slices);
        }
    }

    private void collectPayables(Long companyId, List<Due> dues) {
        for (AccountsPayable payable : payableRepository.findByCompanyIdAndStatus(companyId, PayableStatus.ACTIVE)) {
            Money balance = payable.balance();
            if (!balance.isPositive()) {
                continue;
            }
            List<Slice> slices = payable.getInstallments().stream()
                    .filter(i -> i.getStatus() != PayableInstallmentStatus.PAID && i.pending().isPositive())
                    .sorted(Comparator.comparing(PayableInstallment::getDueDate))
                    .map(i -> new Slice(i.getNumber(), i.getDueDate(), i.pending()))
                    .toList();
            allocate(dues, payable.getId(), payable.getDocumentNumber(), payable.getPartnerId(), balance,
                    payable.getIssueDate(), slices);
        }
    }

    private static void allocate(List<Due> dues, Long id, String document, Long counterpartyId, Money balance,
                                 LocalDate fallback, List<Slice> slices) {
        Money remaining = balance;
        LocalDate last = fallback;
        for (Slice slice : slices) {
            if (!remaining.isPositive()) {
                return;
            }
            Money part = slice.amount().cappedAt(remaining);
            dues.add(new Due(id, document, counterpartyId, slice.number(), slice.date(), part));
            remaining = remaining.minus(part);
            last = slice.date();
        }
        if (remaining.isPositive()) {
            dues.add(new Due(id, document, counterpartyId, null, last, remaining));
        }
    }

    private record Slice(Integer number, LocalDate date, Money amount) {
    }

    private record Due(Long documentId, String document, Long counterpartyId, Integer installment,
                       LocalDate dueDate, Money amount) {
    }

    private static final class Accumulator {
        private final Money zero = Money.zero(TreasuryPolicy.baseCurrency());
        private final Map<TreasuryAgingBucket, Money> buckets = new EnumMap<>(TreasuryAgingBucket.class);
        private Money total = zero;
        private Money overdue = zero;
        private Money advances = zero;

        void add(TreasuryAgingBucket bucket, Money amount) {
            buckets.merge(bucket, amount, Money::plus);
            total = total.plus(amount);
            if (bucket != TreasuryAgingBucket.CURRENT) {
                overdue = overdue.plus(amount);
            }
        }

        void addAdvance(Money amount) {
            advances = advances.plus(amount);
        }

        AgingRow row(Long id, String name) {
            Map<String, MoneyDto> values = new LinkedHashMap<>();
            for (TreasuryAgingBucket bucket : TreasuryAgingBucket.values()) {
                values.put(bucket.name(), MoneyDto.from(buckets.getOrDefault(bucket, zero)));
            }
            return new AgingRow(id, name, values, MoneyDto.from(total), MoneyDto.from(overdue), MoneyDto.from(advances));
        }
    }
}
