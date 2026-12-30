package com.valeerp.partner;

/** Límites y reglas de la ficha unificada de cliente. */
public final class PartnerCustomerPolicy {

    public static final int NAME_LENGTH = 200;
    public static final int EMAIL_LENGTH = 255;
    public static final int PHONE_LENGTH = 60;
    public static final int ADDRESS_LENGTH = 400;
    public static final int DOCUMENT_LENGTH = 64;

    private PartnerCustomerPolicy() {
    }

    public static String clip(String value, int length) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= length ? trimmed : trimmed.substring(0, length);
    }
}
