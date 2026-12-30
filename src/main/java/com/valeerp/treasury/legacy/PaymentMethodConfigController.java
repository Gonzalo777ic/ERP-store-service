package com.valeerp.treasury.legacy;

import com.valeerp.kernel.access.RequiresPermission;
import com.valeerp.kernel.access.WritePermission;
import com.valeerp.treasury.PaymentMethodCreateRequest;
import com.valeerp.treasury.PaymentMethodResponse;
import com.valeerp.treasury.PaymentMethodService;
import com.valeerp.treasury.PaymentMethodUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Ruta legacy {@code /api/store/payment-methods}. Adaptador del catálogo único de tesorería.
 */
@RestController
@RequestMapping("/api/store/payment-methods")
@RequiredArgsConstructor
public class PaymentMethodConfigController {

    private final PaymentMethodService paymentMethodService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ROLE_USER', 'ROLE_SELLER', 'ROLE_VENDOR', 'ROLE_CLIENT')")
    public List<PaymentMethodResponse> getAll() {
        return paymentMethodService.list().stream().map(PaymentMethodResponse::from).toList();
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_METHOD_CREATE)
    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<PaymentMethodResponse> create(@RequestBody Map<String, Object> body) {
        PaymentMethodCreateRequest request = new PaymentMethodCreateRequest(
                text(body.get("code")),
                text(body.get("name")),
                kind(body),
                flag(body.get("requiresReference"))
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(PaymentMethodResponse.from(paymentMethodService.create(request)));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_METHOD_WRITE)
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<PaymentMethodResponse> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        PaymentMethodUpdateRequest request = new PaymentMethodUpdateRequest(
                text(body.get("code")),
                text(body.get("name")),
                kind(body),
                flag(body.get("requiresReference"))
        );
        return ResponseEntity.ok(PaymentMethodResponse.from(paymentMethodService.update(id, request)));
    }

    @RequiresPermission(WritePermission.ACCOUNTING_PAYMENT_METHOD_UNLINK)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        paymentMethodService.retire(id);
        return ResponseEntity.noContent().build();
    }

    private static String kind(Map<String, Object> body) {
        String kind = text(body.get("kind"));
        return kind == null ? text(body.get("type")) : kind;
    }

    private static Boolean flag(Object value) {
        return value instanceof Boolean flag ? flag : null;
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text;
    }
}
