package com.valeerp.partner;

import com.valeerp.kernel.DomainException;

import java.util.Locale;
import java.util.Set;

/** Tipo de documento de la ficha de cliente y su equivalente en Partner. */
public enum CustomerDocumentKind {
    RUC_20("RUC 20", DocumentType.RUC, false),
    RUC_10("RUC 10", DocumentType.RUC, true),
    DNI("DNI", DocumentType.DNI, true),
    CE("Carné de extranjería", DocumentType.CE, false),
    PASSPORT("Pasaporte", DocumentType.PASSPORT, false),
    CPTP("CPTP", null, false),
    FOREIGN_TAX_ID("Doc. trib. no domiciliado", null, false),
    NO_RUC("Sin RUC", null, false);

    private static final Set<String> NATURAL_RUC_PREFIXES = Set.of("10", "15", "16", "17");
    private static final int RUC_PREFIX_LENGTH = 2;

    private final String label;
    private final DocumentType documentType;
    private final boolean naturalPerson;

    CustomerDocumentKind(String label, DocumentType documentType, boolean naturalPerson) {
        this.label = label;
        this.documentType = documentType;
        this.naturalPerson = naturalPerson;
    }

    public String label() {
        return label;
    }

    /** Nulo cuando el tipo no tiene equivalente en el catálogo de Partner. */
    public DocumentType documentType() {
        return documentType;
    }

    public boolean naturalPerson() {
        return naturalPerson;
    }

    public static CustomerDocumentKind require(String raw, String number) {
        if (raw == null || raw.isBlank()) {
            throw new DomainException("El tipo de documento es obligatorio");
        }
        String key = raw.trim().toUpperCase(Locale.ROOT);
        if (DocumentType.RUC.name().equals(key)) {
            return of(DocumentType.RUC, number);
        }
        try {
            return valueOf(key);
        } catch (IllegalArgumentException ex) {
            throw new DomainException("Tipo de documento no soportado: " + raw);
        }
    }

    public static CustomerDocumentKind of(DocumentType type, String number) {
        if (type == null) {
            return null;
        }
        if (type == DocumentType.RUC) {
            String digits = number == null ? "" : number.trim();
            boolean natural = digits.length() >= RUC_PREFIX_LENGTH
                    && NATURAL_RUC_PREFIXES.contains(digits.substring(0, RUC_PREFIX_LENGTH));
            return natural ? RUC_10 : RUC_20;
        }
        return valueOf(type.name());
    }

    static CustomerDocumentKind parseLegacy(String raw, String number) {
        try {
            return require(raw, number);
        } catch (DomainException ex) {
            return null;
        }
    }
}
