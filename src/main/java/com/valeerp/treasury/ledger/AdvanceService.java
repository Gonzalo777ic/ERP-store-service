package com.valeerp.treasury.ledger;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.payable.AccountsPayable;
import com.valeerp.payable.AccountsPayableService;
import com.valeerp.payable.PayableInstallment;
import com.valeerp.payable.PayableInstallmentStatus;
import com.valeerp.payable.PayableStatus;
import com.valeerp.receivable.ReceivableDescriptor;
import com.valeerp.store.service.model.AccountsReceivable;
import com.valeerp.store.service.model.AccountsReceivableStatus;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementType;
import com.valeerp.store.service.model.Collection;
import com.valeerp.store.service.model.Sale;
import com.valeerp.store.service.repository.AccountsReceivableRepository;
import com.valeerp.store.service.repository.CollectionRepository;
import com.valeerp.treasury.CashChannel;
import com.valeerp.treasury.CashRegister;
import com.valeerp.treasury.CashRegisterService;
import com.valeerp.treasury.CashSession;
import com.valeerp.treasury.CashSessionRepository;
import com.valeerp.treasury.MoneyDto;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.SettlementEvent;
import com.valeerp.treasury.TreasuryCashMovementService;
import com.valeerp.treasury.TreasuryPolicy;
import com.valeerp.treasury.ledger.AdvanceDtos.ApplyRequest;
import com.valeerp.treasury.ledger.AdvanceDtos.CreateRequest;
import com.valeerp.treasury.ledger.AdvanceDtos.Response;
import com.valeerp.treasury.ledger.AdvanceDtos.Target;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AdvanceService {

    private final AdvanceRepository repository;
    private final CounterpartyDirectory directory;
    private final PaymentMethodService paymentMethodService;
    private final TreasuryCashMovementService movementService;
    private final CashSessionRepository sessionRepository;
    private final CashRegisterService registerService;
    private final AccountsReceivableRepository receivableRepository;
    private final CollectionRepository collectionRepository;
    private final AccountsPayableService payableService;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher events;

    public AdvanceService(AdvanceRepository repository, CounterpartyDirectory directory,
                          PaymentMethodService paymentMethodService, TreasuryCashMovementService movementService,
                          CashSessionRepository sessionRepository, CashRegisterService registerService,
                          AccountsReceivableRepository receivableRepository, CollectionRepository collectionRepository,
                          AccountsPayableService payableService, TimeProvider timeProvider,
                          ApplicationEventPublisher events) {
        this.events = events;
        this.repository = repository;
        this.directory = directory;
        this.paymentMethodService = paymentMethodService;
        this.movementService = movementService;
        this.sessionRepository = sessionRepository;
        this.registerService = registerService;
        this.receivableRepository = receivableRepository;
        this.collectionRepository = collectionRepository;
        this.payableService = payableService;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public Page<Response> list(Long companyId, CounterpartySide side, Pageable pageable) {
        directory.requireScope(companyId, side);
        Page<Advance> page = repository.findByCompanyIdAndSide(companyId, side, pageable);
        Map<Long, String> names = directory.names(side,
                page.getContent().stream().map(Advance::getCounterpartyId).collect(Collectors.toSet()));
        return page.map(a -> Response.from(a, CounterpartyDirectory.nameOf(side, names, a.getCounterpartyId())));
    }

    @Transactional
    public Response create(CreateRequest request) {
        directory.requireScope(request.companyId(), request.side());
        if (!directory.hasLedger(request.companyId(), request.side())) {
            throw new DomainException("Los anticipos de clientes solo se registran en la empresa por defecto");
        }
        CounterpartyDirectory.Counterparty counterparty = directory.requireActive(request.side(), request.counterpartyId());
        PaymentMethod method = paymentMethodService.require(request.paymentMethodId());
        if (method.isRequiresReference() && (request.reference() == null || request.reference().isBlank())) {
            throw new DomainException("El método de pago exige referencia externa");
        }
        String currency = request.currency() == null || request.currency().isBlank()
                ? TreasuryPolicy.baseCurrency() : Currency.of(request.currency()).code();
        CashSession session = null;
        if (request.cashSessionId() != null) {
            session = sessionRepository.findById(request.cashSessionId())
                    .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Sesión de caja no encontrada"));
            CashRegister register = registerService.require(session.getCashRegisterId());
            if (!register.getCompanyId().equals(request.companyId())) {
                throw new DomainException("La caja pertenece a otra compañía");
            }
            currency = session.getCurrencyCode();
        }
        LocalDate today = TreasuryPolicy.today(timeProvider.now());
        LocalDate date = request.advanceDate() == null ? today : request.advanceDate();
        if (date.isAfter(today)) {
            throw new DomainException("La fecha del anticipo no puede ser futura");
        }
        Advance advance = repository.save(Advance.register(request.companyId(), request.side(), counterparty.id(),
                date, Money.of(request.amount(), currency), method.getId(), request.bankAccountId(),
                request.cashSessionId(), request.reference(), request.concept(), Actors.current(), timeProvider.now()));

        boolean customer = advance.getSide() == CounterpartySide.CUSTOMER;
        String concept = (customer ? "Anticipo de cliente " : "Anticipo a proveedor ") + advance.number()
                + " · " + counterparty.name();
        if (concept.length() > TreasuryPolicy.CONCEPT_MAX_LENGTH) {
            concept = concept.substring(0, TreasuryPolicy.CONCEPT_MAX_LENGTH);
        }
        CashMovementType type = customer ? CashMovementType.INCOME : CashMovementType.EXPENSE;
        CashMovement movement;
        if (session != null) {
            movement = movementService.recordOnSession(session, type, advance.money(), method, concept,
                    TreasuryPolicy.SOURCE_ADVANCE, advance.getId());
        } else {
            movement = movementService.save(CashMovement.record(type, advance.money(), CashChannel.BANK, method,
                    null, null, advance.getBankAccountId(), concept, advance.getReference(),
                    TreasuryPolicy.SOURCE_ADVANCE, advance.getId(), Actors.currentActor(), timeProvider.now()));
        }
        advance.linkMovement(movement.getId());
        events.publishEvent(new SettlementEvent(directionOf(advance), SettlementEvent.Source.ADVANCE,
                advance.getId(), advance.getCompanyId(), date, advance.money(), method.getId(), concept, false));
        return Response.from(repository.save(advance), counterparty.name());
    }

    @Transactional(readOnly = true)
    public List<Target> targets(Long id) {
        Advance advance = repository.findById(id).orElseThrow(AdvanceService::notFound);
        Money available = advance.available();
        if (!available.isPositive()) {
            return List.of();
        }
        if (advance.getSide() == CounterpartySide.CUSTOMER) {
            return directory.receivables(advance.getCompanyId(), advance.getCounterpartyId()).stream()
                    .filter(r -> r.getStatus() == AccountsReceivableStatus.ACTIVE
                            && r.getCurrencyCode().equals(advance.getCurrencyCode()) && r.balance().isPositive())
                    .map(r -> new Target(r.getId(), receivableNumber(r), r.getSale().getSaleDate().toLocalDate(),
                            receivableDue(r), MoneyDto.from(r.balance()),
                            MoneyDto.from(r.balance().cappedAt(available))))
                    .toList();
        }
        return directory.payables(advance.getCompanyId(), advance.getCounterpartyId()).stream()
                .filter(p -> p.getStatus() == PayableStatus.ACTIVE
                        && p.getCurrencyCode().equals(advance.getCurrencyCode()) && p.balance().isPositive())
                .map(p -> new Target(p.getId(), p.getDocumentNumber(), p.getIssueDate(), payableDue(p),
                        MoneyDto.from(p.balance()), MoneyDto.from(p.balance().cappedAt(available))))
                .toList();
    }

    @Transactional
    public Response apply(Long id, ApplyRequest request) {
        if (request == null || request.documentId() == null) {
            throw new DomainException("El documento es obligatorio");
        }
        Advance advance = lock(id);
        Money value = Money.of(request.amount(), advance.getCurrencyCode());
        advance.requireApplicable(value);
        LocalDate today = TreasuryPolicy.today(timeProvider.now());
        if (advance.getSide() == CounterpartySide.CUSTOMER) {
            if (!directory.hasLedger(advance.getCompanyId(), CounterpartySide.CUSTOMER)) {
                throw new DomainException("La CxC no pertenece a esta compañía");
            }
            AccountsReceivable receivable = receivableRepository.findForUpdate(request.documentId())
                    .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cuenta por cobrar no encontrada"));
            receivable.requireCollectable(advance.getCounterpartyId(), value);
            Collection collection = collectionRepository.saveAndFlush(Collection.confirm(receivable.getSale(),
                    receivable, value, paymentMethodService.requireHistorical(advance.getPaymentMethodId()),
                    advance.number(), LocalDateTime.now()));
            receivable.applyPayment(collection, null);
            receivableRepository.save(receivable);
            advance.apply(receivable.getId(), receivableNumber(receivable), collection.getId(), today, value,
                    Actors.current());
        } else {
            Long paymentId = payableService.applyTreasuryPayment(request.documentId(), advance.getCompanyId(),
                    advance.getCounterpartyId(), today, value, advance.number(), advance.getPaymentMethodId());
            AccountsPayable payable = payableService.require(request.documentId());
            advance.apply(payable.getId(), payable.getDocumentNumber(), paymentId, today, value, Actors.current());
        }
        return response(repository.saveAndFlush(advance));
    }

    @Transactional
    public Response voidAdvance(Long id, String reason) {
        Advance advance = lock(id);
        advance.voidAdvance(timeProvider.now());
        movementService.requireOpenSession(advance.getCashSessionId());
        if (advance.getCashMovementId() != null) {
            movementService.voidMovement(advance.getCashMovementId(), reason);
        }
        events.publishEvent(SettlementEvent.reversal(directionOf(advance), SettlementEvent.Source.ADVANCE,
                advance.getId(), advance.getCompanyId()));
        return response(repository.save(advance));
    }

    private static SettlementEvent.Direction directionOf(Advance advance) {
        return advance.getSide() == CounterpartySide.CUSTOMER
                ? SettlementEvent.Direction.COLLECTION : SettlementEvent.Direction.PAYMENT;
    }

    private Response response(Advance advance) {
        Map<Long, String> names = directory.names(advance.getSide(), List.of(advance.getCounterpartyId()));
        return Response.from(advance,
                CounterpartyDirectory.nameOf(advance.getSide(), names, advance.getCounterpartyId()));
    }

    private Advance lock(Long id) {
        return repository.findForUpdate(id).orElseThrow(AdvanceService::notFound);
    }

    private static DomainException notFound() {
        return new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Anticipo no encontrado");
    }

    static String receivableNumber(AccountsReceivable receivable) {
        String fiscal = ReceivableDescriptor.fiscalNumber(receivable.getSale());
        return fiscal != null ? fiscal : ReceivableDescriptor.number(receivable);
    }

    static LocalDate receivableDue(AccountsReceivable receivable) {
        Sale sale = receivable.getSale();
        if (sale.getDueDate() == null && receivable.getInstallments().stream().noneMatch(ReceivableDescriptor::isPending)) {
            return sale.getSaleDate().toLocalDate();
        }
        return ReceivableDescriptor.dueDate(receivable);
    }

    static LocalDate payableDue(AccountsPayable payable) {
        return payable.getInstallments().stream()
                .filter(i -> i.getStatus() != PayableInstallmentStatus.PAID)
                .map(PayableInstallment::getDueDate)
                .min(LocalDate::compareTo)
                .orElse(payable.getIssueDate());
    }
}
