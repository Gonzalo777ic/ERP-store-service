package com.valeerp.treasury;

import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.partner.Partner;
import com.valeerp.partner.PartnerRepository;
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
import com.valeerp.treasury.CashFlowResponse.Item;
import com.valeerp.treasury.CashFlowResponse.Period;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Flujo de caja proyectado a partir de los vencimientos pendientes de CxC y CxP. */
@Service
public class CashFlowService {

    public static final String RECEIVABLE = "RECEIVABLE";
    private static final String PAYABLE = "PAYABLE";
    private static final String UNKNOWN_PARTNER_PREFIX = "Proveedor #";

    private final AccountsReceivableRepository receivableRepository;
    private final AccountsPayableRepository payableRepository;
    private final ReceivableDescriptor receivableDescriptor;
    private final PartnerRepository partnerRepository;
    private final CurrencyConversionService conversionService;
    private final TimeProvider timeProvider;

    public CashFlowService(AccountsReceivableRepository receivableRepository, AccountsPayableRepository payableRepository,
                           ReceivableDescriptor receivableDescriptor, PartnerRepository partnerRepository,
                           CurrencyConversionService conversionService,
                           TimeProvider timeProvider) {
        this.receivableRepository = receivableRepository;
        this.payableRepository = payableRepository;
        this.receivableDescriptor = receivableDescriptor;
        this.partnerRepository = partnerRepository;
        this.conversionService = conversionService;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public CashFlowResponse project(Long companyId, LocalDate fromDate, LocalDate toDate,
                                    CashFlowGrouping grouping, BigDecimal opening, boolean includeOverdue) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        LocalDate today = TreasuryPolicy.today(timeProvider.now());
        LocalDate from = fromDate == null ? today : fromDate;
        LocalDate to = toDate == null ? from.plusDays(TreasuryPolicy.CASH_FLOW_DEFAULT_DAYS - 1L) : toDate;
        if (to.isBefore(from)) {
            throw new DomainException("La fecha final no puede ser anterior a la inicial");
        }
        if (ChronoUnit.DAYS.between(from, to) >= TreasuryPolicy.CASH_FLOW_MAX_DAYS) {
            throw new DomainException("El rango máximo es de " + TreasuryPolicy.CASH_FLOW_MAX_DAYS + " días");
        }
        CashFlowGrouping step = grouping == null ? CashFlowGrouping.WEEK : grouping;
        String base = TreasuryPolicy.baseCurrency();
        Money start = Money.of(opening == null ? BigDecimal.ZERO : opening, base);

        boolean receivablesIncluded = CompanyContext.current().equals(companyId);
        List<Due> dues = new ArrayList<>();
        if (receivablesIncluded) {
            collectReceivables(dues);
        }
        collectPayables(companyId, dues);

        CurrencyConversionService.Converter converter = conversionService.converter();
        Set<String> missing = new TreeSet<>();
        List<Item> items = new ArrayList<>();
        dues.sort(Comparator.comparing(Due::date).thenComparing(Due::kind).thenComparing(Due::documentId));
        for (Due due : dues) {
            boolean overdue = due.date().isBefore(from);
            if (due.date().isAfter(to) || (overdue && !includeOverdue)) {
                continue;
            }
            CurrencyConversionService.Conversion conversion = converter.convert(due.amount(), today);
            if (!conversion.available()) {
                missing.add(due.amount().currency());
            }
            items.add(new Item(due.kind(), due.documentId(), due.document(), due.partner(), due.installment(),
                    due.date(), overdue, conversion.original(), conversion.converted()));
        }

        List<Period> periods = new ArrayList<>();
        Money running = start;
        Money totalIn = Money.zero(base);
        Money totalOut = Money.zero(base);
        if (includeOverdue) {
            List<Item> late = items.stream().filter(Item::overdue).toList();
            if (!late.isEmpty()) {
                Period period = period(late.get(0).dueDate(), from.minusDays(1), true, late, running);
                periods.add(period);
                running = period.cumulative().toMoney();
            }
        }
        LocalDate cursor = from;
        while (!cursor.isAfter(to)) {
            LocalDate nextStart = step.next(step.start(cursor));
            LocalDate end = nextStart.minusDays(1).isAfter(to) ? to : nextStart.minusDays(1);
            LocalDate begin = cursor;
            List<Item> slice = items.stream()
                    .filter(item -> !item.dueDate().isBefore(begin) && !item.dueDate().isAfter(end))
                    .toList();
            Period period = period(begin, end, false, slice, running);
            periods.add(period);
            running = period.cumulative().toMoney();
            cursor = nextStart;
        }
        for (Period period : periods) {
            totalIn = totalIn.plus(period.inflow().toMoney());
            totalOut = totalOut.plus(period.outflow().toMoney());
        }
        return new CashFlowResponse(companyId, from, to, step.name(), base, receivablesIncluded,
                MoneyDto.from(start), MoneyDto.from(totalIn), MoneyDto.from(totalOut),
                MoneyDto.from(totalIn.minus(totalOut)), MoneyDto.from(running),
                List.copyOf(missing), periods, items);
    }

    private static Period period(LocalDate start, LocalDate end, boolean overdue, List<Item> items, Money previous) {
        String base = TreasuryPolicy.baseCurrency();
        Money in = Money.zero(base);
        Money out = Money.zero(base);
        for (Item item : items) {
            if (item.amount() == null) {
                continue;
            }
            if (RECEIVABLE.equals(item.kind())) {
                in = in.plus(item.amount().toMoney());
            } else {
                out = out.plus(item.amount().toMoney());
            }
        }
        Money net = in.minus(out);
        return new Period(start, end, overdue, MoneyDto.from(in), MoneyDto.from(out), MoneyDto.from(net),
                MoneyDto.from(previous.plus(net)));
    }

    private void collectReceivables(List<Due> dues) {
        List<AccountsReceivable> open = receivableRepository.findWithSaleByStatus(AccountsReceivableStatus.ACTIVE)
                .stream().filter(ReceivableDescriptor::isOpen).toList();
        Map<Long, String> names = receivableDescriptor.customerNames(open);
        for (AccountsReceivable receivable : open) {
            Sale sale = receivable.getSale();
            LocalDate fallback = sale.getDueDate() != null ? sale.getDueDate().toLocalDate()
                    : sale.getSaleDate().toLocalDate();
            List<Slice> slices = receivable.getInstallments().stream()
                    .filter(ReceivableDescriptor::isPending)
                    .sorted(Comparator.comparing(Installment::getDueDate))
                    .map(i -> new Slice(i.getNumber(), i.getDueDate(), i.pendingAmount()))
                    .toList();
            allocate(dues, RECEIVABLE, receivable.getId(), ReceivableDescriptor.number(receivable),
                    ReceivableDescriptor.customerName(sale, names), receivable.balance(), fallback, slices);
        }
    }

    private void collectPayables(Long companyId, List<Due> dues) {
        List<AccountsPayable> open = payableRepository.findByCompanyIdAndStatus(companyId, PayableStatus.ACTIVE);
        Set<Long> partnerIds = open.stream().map(AccountsPayable::getPartnerId).collect(Collectors.toSet());
        Map<Long, String> names = new HashMap<>();
        if (!partnerIds.isEmpty()) {
            for (Partner partner : partnerRepository.findAllById(partnerIds)) {
                names.put(partner.getId(), partner.getName());
            }
        }
        for (AccountsPayable payable : open) {
            Money balance = payable.balance();
            if (!balance.isPositive()) {
                continue;
            }
            List<Slice> slices = payable.getInstallments().stream()
                    .filter(i -> i.getStatus() != PayableInstallmentStatus.PAID && i.pending().isPositive())
                    .sorted(Comparator.comparing(PayableInstallment::getDueDate))
                    .map(i -> new Slice(i.getNumber(), i.getDueDate(), i.pending()))
                    .toList();
            allocate(dues, PAYABLE, payable.getId(), payable.getDocumentNumber(),
                    names.getOrDefault(payable.getPartnerId(), UNKNOWN_PARTNER_PREFIX + payable.getPartnerId()),
                    balance, payable.getIssueDate(), slices);
        }
    }

    /** Reparte el saldo del documento entre sus cuotas pendientes sin excederlo. */
    private static void allocate(List<Due> dues, String kind, Long id, String document, String partner,
                                 Money balance, LocalDate fallback, List<Slice> slices) {
        Money remaining = balance;
        LocalDate last = fallback;
        for (Slice slice : slices) {
            if (!remaining.isPositive()) {
                return;
            }
            Money part = slice.amount().cappedAt(remaining);
            dues.add(new Due(kind, id, document, partner, slice.number(), slice.date(), part));
            remaining = remaining.minus(part);
            last = slice.date();
        }
        if (remaining.isPositive()) {
            dues.add(new Due(kind, id, document, partner, null, last, remaining));
        }
    }

    private record Slice(Integer number, LocalDate date, Money amount) {
    }

    private record Due(String kind, Long documentId, String document, String partner, Integer installment,
                       LocalDate date, Money amount) {
    }
}
