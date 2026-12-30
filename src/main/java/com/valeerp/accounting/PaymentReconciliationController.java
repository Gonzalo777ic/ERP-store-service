package com.valeerp.accounting;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Cobros/pagos y conciliación hacia facturas (#76).
 * Alta/publicación de facturas: {@link InvoiceDocumentController}.
 */
@RestController
@RequestMapping("/api/accounting/payments")
public class PaymentReconciliationController {

    private final PaymentReconciliationService reconciliationService;

    public PaymentReconciliationController(PaymentReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping
    public List<PaymentResponse> list(@RequestParam Long companyId) {
        return reconciliationService.listPayments(companyId).stream().map(PaymentResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable Long id) {
        return PaymentResponse.from(reconciliationService.requirePayment(id));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_CREATE)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse create(@RequestBody PaymentCreateRequest request) {
        return PaymentResponse.from(reconciliationService.createPayment(request));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_WRITE)
    @PostMapping("/{id}/confirm")
    public PaymentResponse confirm(@PathVariable Long id,
                                   @RequestBody(required = false) ConfirmRequest request) {
        return PaymentResponse.from(reconciliationService.confirmPayment(id,
                request == null ? null : request.paymentMethodId()));
    }

    public record ConfirmRequest(Long paymentMethodId) {
    }

    @GetMapping("/{id}/candidates")
    public List<PaymentCandidateResponse> candidates(@PathVariable Long id) {
        return reconciliationService.candidates(id);
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_WRITE)
    @PostMapping("/{id}/cancel")
    public PaymentResponse cancel(@PathVariable Long id) {
        return PaymentResponse.from(reconciliationService.cancelPayment(id));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_WRITE)
    @PostMapping("/{id}/reconcile")
    public PaymentResponse reconcile(@PathVariable Long id, @RequestBody PaymentReconcileRequest request) {
        return PaymentResponse.from(reconciliationService.reconcile(id, request));
    }
}
