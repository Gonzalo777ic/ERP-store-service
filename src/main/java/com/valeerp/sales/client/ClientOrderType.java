package com.valeerp.sales.client;

import com.valeerp.kernel.DomainException;

public enum ClientOrderType {
    LOCAL("Local"),
    EXPORT("Exportación");

    private final String label;

    ClientOrderType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ClientOrderType require(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El tipo de pedido es obligatorio");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Tipo de pedido no soportado");
        }
    }
}
