package com.valeerp.partner;

import com.valeerp.kernel.DomainException;

import java.util.Locale;

public enum CustomerOrderKind {
    LOCAL("Local"),
    EXPORT("Exportación");

    private final String label;

    CustomerOrderKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static CustomerOrderKind require(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El tipo de pedido es obligatorio");
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Tipo de pedido no soportado");
        }
    }
}
