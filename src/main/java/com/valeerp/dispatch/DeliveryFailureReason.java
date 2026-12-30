package com.valeerp.dispatch;

import com.valeerp.kernel.DomainException;

import java.util.Locale;

/**
 * Motivo por el que un intento de entrega no se completó.
 */
public enum DeliveryFailureReason {
    RECIPIENT_ABSENT("Destinatario ausente", false),
    REFUSED("Rechazada por el destinatario", false),
    WRONG_ADDRESS("Dirección incorrecta o no ubicada", false),
    DAMAGED_GOODS("Mercadería dañada", false),
    TRANSPORT_ISSUE("Incidencia en el transporte", false),
    OTHER("Otro motivo", true);

    private final String label;
    private final boolean requiresObservations;

    DeliveryFailureReason(String label, boolean requiresObservations) {
        this.label = label;
        this.requiresObservations = requiresObservations;
    }

    public String label() {
        return label;
    }

    public boolean requiresObservations() {
        return requiresObservations;
    }

    public static DeliveryFailureReason parseOptional(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return DeliveryFailureReason.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Motivo de entrega fallida no soportado");
        }
    }
}
