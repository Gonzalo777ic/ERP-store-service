package com.valeerp.partner;

import com.valeerp.kernel.DomainException;

import java.util.Locale;

public enum CustomerCommerceMethod {
    RECEIPT_TO_INVOICE("Recepción a factura"),
    INVOICE_TO_RECEIPT("Factura a recepción");

    private final String label;

    CustomerCommerceMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static CustomerCommerceMethod require(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El método de comercialización es obligatorio");
        }
        try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Método de comercialización no soportado");
        }
    }
}
