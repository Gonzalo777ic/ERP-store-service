package com.valeerp.sales.client;

public record SalesClientWrite(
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
        String code,
        String currencyCode,
        Long paymentTermId,
        String commerceMethod,
        String streetType,
        String streetName,
        String streetNumber,
        String apartment,
        String district,
        String observations
) {
}
