package com.valeerp.partner;

/** Vista de la ficha unificada de cliente. {@code id} es el id del Partner. */
public record PartnerCustomerView(
        Long id,
        String countryCode,
        String documentKind,
        String documentNumber,
        String legalName,
        String tradeName,
        String paternalSurname,
        String maternalSurname,
        Long salespersonUserId,
        String salespersonName,
        Long sectorId,
        Long subsectorId,
        Long priceListId,
        String orderType,
        String email,
        String phone,
        String address,
        String code,
        String currencyCode,
        Long paymentTermId,
        String commerceMethod,
        String streetType,
        String streetName,
        String streetNumber,
        String apartment,
        String district,
        String observations,
        boolean profileComplete,
        boolean active,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy
) {

    public static PartnerCustomerView of(Partner partner, PartnerCustomerProfile profile) {
        CustomerDocumentKind kind = kindOf(partner, profile);
        String number = partner.hasDocument() ? partner.getDocumentNumber()
                : profile == null ? null : profile.getAlternateDocument();
        PartnerAddress primary = partner.primaryAddress();
        Long priceListId = partner.getPriceListRef() != null ? partner.getPriceListRef().getId()
                : profile == null ? null : profile.getLegacyPriceListId();
        Long paymentTermId = partner.getPaymentTerm() != null ? partner.getPaymentTerm().getId()
                : profile == null ? null : profile.getLegacyPaymentTermId();
        if (profile == null) {
            return new PartnerCustomerView(partner.getId(), null, kind == null ? null : kind.name(), number,
                    partner.getName(), partner.getTradeName(), null, null, null, null, null, null,
                    priceListId, null, partner.getEmail(), partner.getPhone(),
                    primary == null ? null : primary.getLine(), null, null, paymentTermId, null,
                    null, null, null, null, null, null, false, !partner.isRetired(),
                    partner.getCreatedAt(), partner.getCreatedBy(), partner.getUpdatedAt(), partner.getUpdatedBy());
        }
        return new PartnerCustomerView(partner.getId(), profile.getCountryCode(), kind.name(), number,
                partner.getName(), partner.getTradeName(), profile.getPaternalSurname(),
                profile.getMaternalSurname(), profile.getSalespersonUserId(), profile.getSalespersonName(),
                profile.getSectorId(), profile.getSubsectorId(), priceListId, profile.getOrderKind().name(),
                partner.getEmail(), partner.getPhone(), primary == null ? null : primary.getLine(),
                profile.getCode(), profile.getCurrencyCode(), paymentTermId, profile.getCommerceMethod().name(),
                profile.getStreetType(), profile.getStreetName(), profile.getStreetNumber(),
                profile.getApartment(), profile.getDistrict(), profile.getObservations(), true,
                !partner.isRetired(),
                partner.getCreatedAt(), partner.getCreatedBy(), partner.getUpdatedAt(), partner.getUpdatedBy());
    }

    private static CustomerDocumentKind kindOf(Partner partner, PartnerCustomerProfile profile) {
        if (!partner.hasDocument()) {
            return profile == null ? null : profile.getDocumentKind();
        }
        if (profile != null && profile.getDocumentKind().documentType() == partner.getDocumentType()) {
            return profile.getDocumentKind();
        }
        return CustomerDocumentKind.of(partner.getDocumentType(), partner.getDocumentNumber());
    }
}
