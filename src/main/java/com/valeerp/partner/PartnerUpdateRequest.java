package com.valeerp.partner;

/**
 * {@code primaryAddressLine} nulo conserva la dirección principal; vacío la da de baja.
 */
public record PartnerUpdateRequest(
        String partnerType,
        String name,
        String tradeName,
        String documentType,
        String documentNumber,
        String email,
        String phone,
        String primaryAddressLine
) {
}
