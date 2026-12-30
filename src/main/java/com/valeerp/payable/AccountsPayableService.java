package com.valeerp.payable;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.TimeProvider;
import com.valeerp.treasury.PaymentMethod;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.SettlementEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class AccountsPayableService {

    private final AccountsPayableRepository accountsPayableRepository;
    private final SupplierInvoices supplierInvoices;
    private final TimeProvider timeProvider;
    private final ApplicationEventPublisher events;
    private final PaymentMethodService paymentMethodService;

    public AccountsPayableService(AccountsPayableRepository accountsPayableRepository,
                                  SupplierInvoices supplierInvoices,
                                  TimeProvider timeProvider,
                                  ApplicationEventPublisher events,
                                  PaymentMethodService paymentMethodService) {
        this.paymentMethodService = paymentMethodService;
        this.events = events;
        this.accountsPayableRepository = accountsPayableRepository;
        this.supplierInvoices = supplierInvoices;
        this.timeProvider = timeProvider;
    }

    public Page<AccountsPayable> list(Long companyId, Pageable pageable) {
        if (companyId == null) {
            throw new DomainException("La compañía es obligatoria");
        }
        return accountsPayableRepository.findByCompanyId(companyId, pageable);
    }

    public AccountsPayable require(Long id) {
        return accountsPayableRepository.findById(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cuenta por pagar no encontrada"));
    }

    @Transactional
    public AccountsPayable openFromSupplierInvoice(Long supplierInvoiceId) {
        SupplierInvoices.SupplierInvoice invoice = supplierInvoices.require(supplierInvoiceId);
        if (!invoice.vendor()) {
            throw new DomainException("Solo una factura proveedor abre CxP");
        }
        accountsPayableRepository.findBySupplierInvoiceId(supplierInvoiceId).ifPresent(existing -> {
            throw new DomainException("Ya existe CxP para la factura " + supplierInvoiceId);
        });
        AccountsPayable payable = AccountsPayable.open(
                invoice.companyId(),
                invoice.partnerId(),
                invoice.id(),
                invoice.documentNumber(),
                invoice.issueDate(),
                invoice.total()
        );
        payable.scheduleSingleInstallment(invoice.dueDate());
        return accountsPayableRepository.save(payable);
    }

    @Transactional
    public AccountsPayable applyPayment(Long id, LocalDate paymentDate, BigDecimal amount, String referenceNumber,
                                        Long paymentMethodId) {
        AccountsPayable payable = require(id);
        if (paymentMethodId != null) {
            PaymentMethod method = paymentMethodService.require(paymentMethodId);
            if (method.isRequiresReference() && (referenceNumber == null || referenceNumber.isBlank())) {
                throw new DomainException("El método de pago exige referencia");
            }
        }
        PayablePayment payment = payable.applyPayment(
                paymentDate == null ? LocalDate.now() : paymentDate,
                Money.of(amount, payable.getCurrencyCode()),
                referenceNumber,
                paymentMethodId
        );
        AccountsPayable saved = accountsPayableRepository.saveAndFlush(payable);
        events.publishEvent(SettlementEvent.payment(SettlementEvent.Source.PAYABLE, payment.getId(),
                payable.getCompanyId(), payment.getPaymentDate(), payment.money(), payment.getPaymentMethodId(),
                "Pago de " + payable.getDocumentNumber()));
        return saved;
    }

    public void validateTreasuryPayment(Long id, Long companyId, Long partnerId, Money amount) {
        require(id).requirePayable(companyId, partnerId, amount);
    }

    @Transactional
    public Long applyTreasuryPayment(Long id, Long companyId, Long partnerId, LocalDate paymentDate,
                                     Money amount, String referenceNumber, Long paymentMethodId) {
        AccountsPayable payable = accountsPayableRepository.findForUpdate(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cuenta por pagar no encontrada"));
        payable.requirePayable(companyId, partnerId, amount);
        PayablePayment payment = payable.applyPayment(paymentDate, amount, referenceNumber, paymentMethodId);
        accountsPayableRepository.saveAndFlush(payable);
        return payment.getId();
    }

    @Transactional
    public void reverseTreasuryPayment(Long id, Long paymentId) {
        AccountsPayable payable = accountsPayableRepository.findForUpdate(id)
                .orElseThrow(() -> new DomainException(DomainExceptionHandler.NOT_FOUND_CODE, "Cuenta por pagar no encontrada"));
        boolean confirmed = payable.getPayments().stream()
                .anyMatch(p -> paymentId.equals(p.getId()) && p.getStatus() == PayablePaymentStatus.CONFIRMED);
        if (confirmed) {
            payable.cancelPayment(paymentId);
            accountsPayableRepository.save(payable);
            publishReversal(payable, paymentId);
        }
    }

    @Transactional
    public AccountsPayable cancelPayment(Long id, Long paymentId) {
        AccountsPayable payable = require(id);
        payable.cancelPayment(paymentId);
        publishReversal(payable, paymentId);
        return accountsPayableRepository.save(payable);
    }

    private void publishReversal(AccountsPayable payable, Long paymentId) {
        events.publishEvent(SettlementEvent.reversal(SettlementEvent.Direction.PAYMENT,
                SettlementEvent.Source.PAYABLE, paymentId, payable.getCompanyId()));
    }

    /**
     * Anula por reverso: cancela la factura proveedor (contra-asiento) y marca la CxP VOIDED.
     */
    @Transactional
    public AccountsPayable voidByReversal(Long id) {
        AccountsPayable payable = require(id);
        if (payable.paidAmount().isPositive()) {
            throw new DomainException("No se anula una CxP con pagos confirmados; cancele pagos primero");
        }
        Long reversalEntryId = null;
        if (payable.getSupplierInvoiceId() != null) {
            reversalEntryId = supplierInvoices.voidByReversal(payable.getSupplierInvoiceId());
        }
        payable.voidByReversal(timeProvider.now(), reversalEntryId);
        return accountsPayableRepository.save(payable);
    }
}
