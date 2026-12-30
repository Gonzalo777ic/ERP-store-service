package com.valeerp.treasury;

import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementType;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.valeerp.payable.AccountsPayableService;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MassVendorPaymentService {

    private final MassVendorPaymentRepository repository;
    private final PaymentMethodService paymentMethodService;
    private final TreasuryCashMovementService cashMovementService;
    private final TimeProvider timeProvider;
    private final AccountsPayableService payableService;
    private final ApplicationEventPublisher events;

    public MassVendorPaymentService(MassVendorPaymentRepository repository,
                                    PaymentMethodService paymentMethodService,
                                    TreasuryCashMovementService cashMovementService,
                                    TimeProvider timeProvider,
                                    AccountsPayableService payableService,
                                    ApplicationEventPublisher events) {
        this.events = events;
        this.payableService = payableService;
        this.repository = repository;
        this.paymentMethodService = paymentMethodService;
        this.cashMovementService = cashMovementService;
        this.timeProvider = timeProvider;
    }

    @Transactional(readOnly = true)
    public Page<MassVendorPayment> list(Long companyId, Pageable pageable) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        return repository.findByCompanyId(companyId, pageable);
    }

    @Transactional(readOnly = true)
    public MassVendorPayment require(Long id) {
        MassVendorPayment batch = repository.findById(id)
                .orElseThrow(() -> new DomainException(
                        DomainExceptionHandler.NOT_FOUND_CODE, "Pago masivo no encontrado"));
        batch.getLines().size();
        return batch;
    }

    @Transactional
    public MassVendorPayment create(MassVendorPaymentCreateRequest request) {
        paymentMethodService.require(request.paymentMethodId());
        String currency = request.currency() == null || request.currency().isBlank()
                ? TreasuryPolicy.DEFAULT_CURRENCY.code()
                : request.currency();
        MassVendorPayment batch = MassVendorPayment.draft(
                request.companyId(),
                request.reference(),
                request.paymentMethodId(),
                request.bankAccountId(),
                request.cashRegisterId(),
                request.cashSessionId(),
                currency,
                request.concept(),
                Actors.currentActor(),
                timeProvider.now()
        );
        List<MassVendorPaymentLineRequest> lines = request.lines() == null ? List.of() : request.lines();
        for (MassVendorPaymentLineRequest line : lines) {
            String lineCurrency = line.currency() == null || line.currency().isBlank()
                    ? currency
                    : line.currency();
            batch.addLine(
                    line.partnerId(),
                    line.payableDocumentId(),
                    Money.of(line.amount(), lineCurrency),
                    line.concept()
            );
        }
        validatePayables(batch);
        return repository.save(batch);
    }

    @Transactional
    public MassVendorPayment confirm(Long id) {
        MassVendorPayment batch = require(id);
        batch.confirm(timeProvider.now());
        return repository.save(batch);
    }

    @Transactional
    public MassVendorPayment post(Long id) {
        MassVendorPayment batch = repository.findForUpdate(id)
                .orElseThrow(() -> new DomainException(
                        DomainExceptionHandler.NOT_FOUND_CODE, "Pago masivo no encontrado"));
        batch.markPosted(timeProvider.now());
        LocalDate paymentDate = TreasuryPolicy.today(timeProvider.now());
        PaymentMethod method = paymentMethodService.require(batch.getPaymentMethodId());
        CashChannel channel = batch.getBankAccountId() != null ? CashChannel.BANK : CashChannel.CASH_REGISTER;
        if (channel == CashChannel.CASH_REGISTER && batch.getCashRegisterId() == null) {
            throw new DomainException("El pago en efectivo exige caja");
        }
        if (channel == CashChannel.CASH_REGISTER) {
            cashMovementService.requireOpenSession(batch.getCashSessionId());
        }
        for (MassVendorPaymentLine line : batch.getLines()) {
            String concept = line.getConcept() == null || line.getConcept().isBlank()
                    ? "Pago proveedor partner " + line.getPartnerId() + " lote " + batch.getReference()
                    : line.getConcept();
            CashMovement movement = CashMovement.record(
                    CashMovementType.EXPENSE,
                    line.amount(),
                    channel,
                    method,
                    batch.getCashRegisterId(),
                    batch.getCashSessionId(),
                    batch.getBankAccountId(),
                    concept,
                    batch.getReference(),
                    TreasuryPolicy.SOURCE_MASS_PAYMENT,
                    batch.getId(),
                    Actors.currentActor(),
                    timeProvider.now()
            );
            CashMovement saved = cashMovementService.save(movement);
            Long paymentId = null;
            if (line.getPayableDocumentId() != null) {
                paymentId = payableService.applyTreasuryPayment(
                        line.getPayableDocumentId(),
                        batch.getCompanyId(),
                        line.getPartnerId(),
                        paymentDate,
                        line.amount(),
                        batch.getReference(),
                        method.getId()
                );
            }
            batch.linkPosting(line, saved.getId(), paymentId);
            if (paymentId != null) {
                events.publishEvent(SettlementEvent.payment(SettlementEvent.Source.PAYABLE, paymentId,
                        batch.getCompanyId(), paymentDate, line.amount(), method.getId(), concept));
            } else {
                events.publishEvent(SettlementEvent.payment(SettlementEvent.Source.MASS_PAYMENT, saved.getId(),
                        batch.getCompanyId(), paymentDate, line.amount(), method.getId(), concept));
            }
        }
        return repository.save(batch);
    }

    private void validatePayables(MassVendorPayment batch) {
        Map<Long, Money> totals = new LinkedHashMap<>();
        Map<Long, Long> partners = new HashMap<>();
        for (MassVendorPaymentLine line : batch.getLines()) {
            Long payableId = line.getPayableDocumentId();
            if (payableId == null) {
                continue;
            }
            payableService.validateTreasuryPayment(payableId, batch.getCompanyId(), line.getPartnerId(), line.amount());
            totals.merge(payableId, line.amount(), Money::plus);
            partners.put(payableId, line.getPartnerId());
        }
        totals.forEach((payableId, total) ->
                payableService.validateTreasuryPayment(payableId, batch.getCompanyId(), partners.get(payableId), total));
    }

    @Transactional
    public MassVendorPayment cancel(Long id) {
        MassVendorPayment batch = require(id);
        batch.cancel(timeProvider.now());
        return repository.save(batch);
    }
}
