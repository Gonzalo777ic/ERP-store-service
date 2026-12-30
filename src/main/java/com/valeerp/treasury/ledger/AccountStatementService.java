package com.valeerp.treasury.ledger;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.PayablePayment;
import com.valeerp.payable.PayablePaymentStatus;
import com.valeerp.payable.PayableStatus;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.Collection;
import com.valeerp.store.service.model.CollectionStatus;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.model.SaleReturn;
import com.valeerp.store.service.model.SaleReturnStatus;
import com.valeerp.treasury.MoneyDto;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.LedgerReportDtos.Statement;
import com.valeerp.treasury.ledger.LedgerReportDtos.StatementAccount;
import com.valeerp.treasury.ledger.LedgerReportDtos.StatementLine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Estado de cuenta por contraparte y moneda.
 * Cargo: aumenta la deuda. Abono: la reduce. El saldo positivo es deuda pendiente.
 */
@Service
public class AccountStatementService {

    private final CounterpartyDirectory directory;
    private final AdvanceRepository advanceRepository;
    private final TimeProvider timeProvider;

    public AccountStatementService(CounterpartyDirectory directory, AdvanceRepository advanceRepository,
                                   TimeProvider timeProvider) {
        this.directory = directory;
        this.advanceRepository = advanceRepository;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public Statement statement(Long companyId, CounterpartySide side, Long counterpartyId,
                               LocalDate from, LocalDate toDate) {
        directory.requireScope(companyId, side);
        LocalDate to = toDate == null ? TreasuryPolicy.today(timeProvider.now()) : toDate;
        if (from != null && to.isBefore(from)) {
            throw new DomainException("La fecha final no puede ser anterior a la inicial");
        }
        CounterpartyDirectory.Counterparty counterparty = directory.require(side, counterpartyId);

        List<Advance> advances = advanceRepository.findByCompanyIdAndSideAndCounterpartyIdAndStatusNot(
                companyId, side, counterpartyId, AdvanceStatus.VOIDED);
        Set<Long> advanceSettlements = advances.stream()
                .flatMap(a -> a.getApplications().stream())
                .map(AdvanceApplication::getSettlementId)
                .collect(Collectors.toCollection(HashSet::new));

        List<Entry> entries = new ArrayList<>();
        if (side == CounterpartySide.CUSTOMER) {
            for (AccountsReceivable receivable : directory.receivables(companyId, counterpartyId)) {
                addReceivable(entries, receivable, advanceSettlements);
            }
        } else {
            for (AccountsPayable payable : directory.payables(companyId, counterpartyId)) {
                if (payable.getStatus() != PayableStatus.VOIDED) {
                    addPayable(entries, payable, advanceSettlements);
                }
            }
        }
        for (Advance advance : advances) {
            String detail = advance.getConcept() != null ? advance.getConcept()
                    : advance.getReference() != null ? "Ref. " + advance.getReference() : "Anticipo registrado";
            entries.add(new Entry(advance.getAdvanceDate(), StatementKind.ADVANCE, advance.number(), detail,
                    advance.money(), false));
        }

        Map<String, List<Entry>> byCurrency = entries.stream()
                .filter(e -> !e.date().isAfter(to))
                .collect(Collectors.groupingBy(e -> e.amount().currency(), TreeMap::new, Collectors.toList()));
        List<StatementAccount> accounts = byCurrency.entrySet().stream()
                .map(e -> account(e.getKey(), e.getValue(), from))
                .toList();
        return new Statement(companyId, side.name(), counterparty, from, to, accounts);
    }

    private static void addReceivable(List<Entry> entries, AccountsReceivable receivable, Set<Long> skipped) {
        Sale sale = receivable.getSale();
        String number = AdvanceService.receivableNumber(receivable);
        String currency = receivable.getCurrencyCode();
        Money original = receivable.total();
        List<Entry> credits = new ArrayList<>();
        if (sale.getReturns() != null) {
            for (SaleReturn saleReturn : sale.getReturns()) {
                if (saleReturn.getStatus() != SaleReturnStatus.CONFIRMED || saleReturn.getTotalRefundAmount() == null) {
                    continue;
                }
                Money refund = Money.of(saleReturn.getTotalRefundAmount(), currency);
                if (!refund.isPositive()) {
                    continue;
                }
                original = original.plus(refund);
                String note = saleReturn.getCreditNote() != null && saleReturn.getCreditNote().getFullDocumentId() != null
                        ? saleReturn.getCreditNote().getFullDocumentId() : "DEV-" + saleReturn.getId();
                credits.add(new Entry(saleReturn.getReturnDate().toLocalDate(), StatementKind.CREDIT_NOTE, note,
                        "Devolución de " + number, refund, false));
            }
        }
        entries.add(new Entry(sale.getSaleDate().toLocalDate(), StatementKind.INVOICE, number,
                "Venta #" + sale.getId(), original, true));
        entries.addAll(credits);
        for (Collection collection : receivable.getCollections()) {
            if (collection.getStatus() != CollectionStatus.CONFIRMED || skipped.contains(collection.getId())) {
                continue;
            }
            String method = collection.getPaymentMethod() == null ? "Cobro" : collection.getPaymentMethod().getName();
            entries.add(new Entry(collection.getCollectionDate().toLocalDate(), StatementKind.PAYMENT, number,
                    describe("Cobro " + method, collection.getReferenceNumber()), collection.money(), false));
        }
    }

    private static void addPayable(List<Entry> entries, AccountsPayable payable, Set<Long> skipped) {
        entries.add(new Entry(payable.getIssueDate(), StatementKind.INVOICE, payable.getDocumentNumber(),
                "Factura de proveedor", payable.total(), true));
        for (PayablePayment payment : payable.getPayments()) {
            if (payment.getStatus() != PayablePaymentStatus.CONFIRMED || skipped.contains(payment.getId())) {
                continue;
            }
            entries.add(new Entry(payment.getPaymentDate(), StatementKind.PAYMENT, payable.getDocumentNumber(),
                    describe("Pago a proveedor", payment.getReferenceNumber()), payment.money(), false));
        }
    }

    private static String describe(String base, String reference) {
        return reference == null || reference.isBlank() ? base : base + " · Ref. " + reference;
    }

    private static StatementAccount account(String currency, List<Entry> entries, LocalDate from) {
        entries.sort(Comparator.comparing(Entry::date).thenComparing(e -> e.charge() ? 0 : 1));
        Money zero = Money.zero(currency);
        Money opening = zero;
        Money charges = zero;
        Money credits = zero;
        Money running = zero;
        List<StatementLine> lines = new ArrayList<>();
        for (Entry entry : entries) {
            running = entry.charge() ? running.plus(entry.amount()) : running.minus(entry.amount());
            if (from != null && entry.date().isBefore(from)) {
                opening = running;
                continue;
            }
            if (entry.charge()) {
                charges = charges.plus(entry.amount());
            } else {
                credits = credits.plus(entry.amount());
            }
            lines.add(new StatementLine(entry.date(), entry.kind().name(), entry.kind().label(), entry.document(),
                    entry.description(),
                    entry.charge() ? MoneyDto.from(entry.amount()) : null,
                    entry.charge() ? null : MoneyDto.from(entry.amount()),
                    MoneyDto.from(running)));
        }
        return new StatementAccount(currency, MoneyDto.from(opening), MoneyDto.from(charges), MoneyDto.from(credits),
                MoneyDto.from(running), lines);
    }

    private record Entry(LocalDate date, StatementKind kind, String document, String description, Money amount,
                         boolean charge) {
    }
}
