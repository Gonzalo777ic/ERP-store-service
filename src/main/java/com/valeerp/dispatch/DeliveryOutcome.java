package com.valeerp.dispatch;

import com.valeerp.kernel.DomainException;

import java.util.Locale;

/**
 * Resultado de un intento de entrega. La entrega conforme cierra el delivery de la guía.
 */
public enum DeliveryOutcome {
    DELIVERED("Entregada", true, false),
    FAILED("Entrega fallida", false, true);

    private final String label;
    private final boolean requiresReceiver;
    private final boolean requiresFailureReason;

    DeliveryOutcome(String label, boolean requiresReceiver, boolean requiresFailureReason) {
        this.label = label;
        this.requiresReceiver = requiresReceiver;
        this.requiresFailureReason = requiresFailureReason;
    }

    public String label() {
        return label;
    }

    public boolean requiresReceiver() {
        return requiresReceiver;
    }

    public boolean requiresFailureReason() {
        return requiresFailureReason;
    }

    public boolean closesDelivery() {
        return this == DELIVERED;
    }

    public static DeliveryOutcome parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El resultado de la entrega es obligatorio");
        }
        try {
            return DeliveryOutcome.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Resultado de entrega no soportado");
        }
    }
}
