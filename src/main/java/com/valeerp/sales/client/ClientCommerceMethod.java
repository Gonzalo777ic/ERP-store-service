package com.valeerp.sales.client;

import com.valeerp.kernel.DomainException;

/** Misma política que abastecimiento: recepción a factura o factura a recepción. */
public enum ClientCommerceMethod {
    RECEIPT_TO_INVOICE("Recepción a factura"),
    INVOICE_TO_RECEIPT("Factura a recepción");

    private final String label;

    ClientCommerceMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static ClientCommerceMethod require(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El método de comercialización es obligatorio");
        }
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Método de comercialización no soportado");
        }
    }
}
