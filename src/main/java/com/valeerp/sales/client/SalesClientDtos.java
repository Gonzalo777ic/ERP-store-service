package com.valeerp.sales.client;

import com.valeerp.partner.PartnerCustomerData;

public final class SalesClientDtos {

    private SalesClientDtos() {
    }

    public record WriteRequest(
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
        PartnerCustomerData toData() {
            return new PartnerCustomerData(
                    countryCode, documentKind, documentNumber, legalName, tradeName,
                    paternalSurname, maternalSurname, salespersonUserId, salespersonName,
                    sectorId, subsectorId, priceListId, orderType, email, code, currencyCode,
                    paymentTermId, commerceMethod, streetType, streetName, streetNumber,
                    apartment, district, observations
            );
        }
    }

    public record Response(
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
            boolean active,
            java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy
    ) {
        static Response from(SalesClient client) {
            return new Response(
                    client.getId(),
                    client.getCountryCode(),
                    client.getDocumentKind(),
                    client.getDocumentNumber(),
                    client.getLegalName(),
                    client.getTradeName(),
                    client.getPaternalSurname(),
                    client.getMaternalSurname(),
                    client.getSalespersonUserId(),
                    client.getSalespersonName(),
                    client.getSectorId(),
                    client.getSubsectorId(),
                    client.getPriceListId(),
                    client.getOrderType().name(),
                    client.getEmail(),
                    client.getCode(),
                    client.getCurrencyCode(),
                    client.getPaymentTermId(),
                    client.getCommerceMethod().name(),
                    client.getStreetType(),
                    client.getStreetName(),
                    client.getStreetNumber(),
                    client.getApartment(),
                    client.getDistrict(),
                    client.getObservations(),
                    !client.isRetired(),
                    client.getCreatedAt(), client.getCreatedBy(), client.getUpdatedAt(), client.getUpdatedBy()
            );
        }
    }
}
