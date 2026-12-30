package com.valeerp.accounting;

import com.valeerp.kernel.Currency;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.SettlementEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Conciliación de cobros/pagos contra facturas locales (#76).
 */
@Service
public class PaymentReconciliationService {

    private final InvoiceDocumentRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher events;
    private final PaymentMethodService paymentMethodService;

    public PaymentReconciliationService(InvoiceDocumentRepository invoiceRepository,
                                        PaymentRepository paymentRepository,
                                        TimeProvider timeProvider,
                                        ApplicationEventPublisher events,
                                        PaymentMethodService paymentMethodService) {
        this.paymentMethodService = paymentMethodService;
        this.events = events;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.timeProvider = timeProvider;
    }

    public List<Payment> listPayments(Long companyId) {
        requireCompany(companyId);
        return paymentRepository.findByCompanyIdOrderByPaymentDateDescIdDesc(companyId);
    }

    public Payment requirePayment(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Pago no encontrado"));
    }

    @Transactional
    public Payment createPayment(PaymentCreateRequest request) {
        if (request == null) {
            throw new DomainException("La solicitud de pago es obligatoria");
        }
        String currency = blankToDefault(request.currencyCode(), Currency.PEN.code());
        Payment payment = Payment.draft(
                request.companyId(),
                request.partnerId(),
                PaymentDirection.require(request.direction()),
                request.paymentDate(),
                Money.of(request.amount(), currency),
                request.referenceNumber()
        );
        assignMethod(payment, request.paymentMethodId());
        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment confirmPayment(Long id, Long paymentMethodId) {
        Payment payment = requirePayment(id);
        assignMethod(payment, paymentMethodId);
        payment.confirm(timeProvider.now());
        boolean inbound = payment.getDirection() == PaymentDirection.INBOUND;
        events.publishEvent(new SettlementEvent(
                inbound ? SettlementEvent.Direction.COLLECTION : SettlementEvent.Direction.PAYMENT,
                SettlementEvent.Source.RECONCILIATION, payment.getId(), payment.getCompanyId(),
                payment.getPaymentDate(), payment.amount(), payment.getPaymentMethodId(),
                (inbound ? "Cobro conciliable #" : "Pago conciliable #") + payment.getId(), false));
        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment reconcile(Long paymentId, PaymentReconcileRequest request) {
        if (request == null || request.allocations() == null || request.allocations().isEmpty()) {
            throw new DomainException("Debe indicar asignaciones para conciliar");
        }
        Payment payment = requirePayment(paymentId);

        Map<Long, Money> amounts = new HashMap<>();
        for (PaymentReconcileRequest.AllocationLine line : request.allocations()) {
            if (line.invoiceId() == null) {
                throw new DomainException("Cada asignación exige invoiceId");
            }
            if (amounts.put(line.invoiceId(), Money.of(line.amount(), payment.getCurrencyCode())) != null) {
                throw new DomainException("La factura " + line.invoiceId() + " está repetida");
            }
        }

        Map<Long, InvoiceDocument> invoices = invoiceRepository.findByIdIn(amounts.keySet()).stream()
                .collect(Collectors.toMap(InvoiceDocument::getId, Function.identity()));

        payment.reconcile(invoices, amounts);
        invoiceRepository.saveAll(invoices.values());
        return paymentRepository.save(payment);
    }

    @Transactional
    public Payment cancelPayment(Long id) {
        Payment payment = requirePayment(id);
        payment.cancel();
        events.publishEvent(SettlementEvent.reversal(
                payment.getDirection() == PaymentDirection.INBOUND
                        ? SettlementEvent.Direction.COLLECTION : SettlementEvent.Direction.PAYMENT,
                SettlementEvent.Source.RECONCILIATION, payment.getId(), payment.getCompanyId()));
        return paymentRepository.save(payment);
    }

    /** Facturas pendientes que este pago puede conciliar, con una sugerencia por antigüedad. */
    @Transactional(readOnly = true)
    public List<PaymentCandidateResponse> candidates(Long paymentId) {
        Payment payment = requirePayment(paymentId);
        Money remaining = payment.unallocated();
        List<PaymentCandidateResponse> result = new ArrayList<>();
        List<InvoiceDocument> invoices = invoiceRepository
                .findByCompanyIdAndPartnerIdAndSideAndStatusOrderByIssueDateAscIdAsc(payment.getCompanyId(),
                        payment.getPartnerId(), payment.getDirection().expectedInvoiceSide(),
                        InvoiceDocumentStatus.POSTED);
        for (InvoiceDocument invoice : invoices) {
            Money residual = invoice.residual();
            if (!payment.getCurrencyCode().equals(invoice.getCurrencyCode()) || !residual.isPositive()) {
                continue;
            }
            Money suggested = residual.cappedAt(remaining);
            remaining = remaining.minus(suggested);
            result.add(new PaymentCandidateResponse(invoice.getId(), invoice.getDocumentNumber(),
                    invoice.getIssueDate(), invoice.getDueDate(), invoice.total().amount(), residual.amount(),
                    suggested.amount(), invoice.getCurrencyCode()));
        }
        return result;
    }

    private void assignMethod(Payment payment, Long paymentMethodId) {
        if (paymentMethodId == null) {
            return;
        }
        PaymentMethod method = paymentMethodService.require(paymentMethodId);
        if (method.isRequiresReference() && payment.getReferenceNumber() == null) {
            throw new DomainException("El método de pago exige referencia");
        }
        payment.payWith(method.getId());
    }

    private static void requireCompany(Long companyId) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
    }

    private static String blankToDefault(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
