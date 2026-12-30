package com.valeerp.partner;

/** Hecho interno que actualiza las proyecciones de lectura de un Partner en la misma transacción. */
public record PartnerChanged(Partner partner, String auth0Id) {

    public static PartnerChanged of(Partner partner) {
        return new PartnerChanged(partner, null);
    }
}
