package com.valeerp.treasury;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Catálogo de métodos de pago para otros contextos. */
@RestController
@RequestMapping("/api/integration/payment-methods")
public class PaymentMethodIntegrationController {

    private final PaymentMethodService service;

    public PaymentMethodIntegrationController(PaymentMethodService service) {
        this.service = service;
    }

    @GetMapping
    public List<PaymentMethodResponse> list() {
        return service.list().stream().map(PaymentMethodResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PaymentMethodResponse get(@PathVariable Long id) {
        return PaymentMethodResponse.from(service.require(id));
    }
}
