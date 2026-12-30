package com.valeerp.treasury.ledger;

public enum CounterpartySide {
    CUSTOMER("Cliente"),
    SUPPLIER("Proveedor");

    private final String label;

    CounterpartySide(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
