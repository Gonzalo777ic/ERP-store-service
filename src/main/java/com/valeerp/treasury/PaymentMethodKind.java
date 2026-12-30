package com.valeerp.treasury;

import com.valeerp.kernel.DomainException;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/**
 * Clases de método de pago persistibles (efectivo, tarjeta, transferencia, billetera).
 */
public enum PaymentMethodKind {

    CASH("Efectivo"),
    CARD("Tarjeta"),
    TRANSFER("Transferencia"),
    WALLET("Billetera");

    /** Nombres que enviaban los clientes legacy de /api/store/payment-methods. */
    private static final Map<String, PaymentMethodKind> LEGACY_ALIASES = Map.of(
            "EFECTIVO", CASH,
            "TARJETA", CARD,
            "TRANSFERENCIA", TRANSFER,
            "ELECTRONICO", WALLET,
            "BILLETERA", WALLET
    );

    private final String label;

    PaymentMethodKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static PaymentMethodKind require(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El tipo de método de pago es obligatorio");
        }
        String normalized = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT);
        PaymentMethodKind legacy = LEGACY_ALIASES.get(normalized);
        if (legacy != null) {
            return legacy;
        }
        try {
            return PaymentMethodKind.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Tipo de método de pago no soportado: " + raw);
        }
    }
}
