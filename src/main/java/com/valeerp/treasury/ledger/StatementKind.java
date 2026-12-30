package com.valeerp.treasury.ledger;

public enum StatementKind {
    INVOICE("Documento"),
    PAYMENT("Pago"),
    CREDIT_NOTE("Nota de crédito"),
    ADVANCE("Anticipo");

    private final String label;

    StatementKind(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
