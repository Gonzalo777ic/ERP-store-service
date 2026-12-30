package com.valeerp.partner;

public record LocalPriceListRefResponse(Long id, Long catalogPriceListId, String code, String name,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static LocalPriceListRefResponse from(LocalPriceListRef ref) {
        return new LocalPriceListRefResponse(
                ref.getId(),
                ref.getCatalogPriceListId(),
                ref.getCode(),
                ref.getName(),
                ref.getCreatedAt(), ref.getCreatedBy(), ref.getUpdatedAt(), ref.getUpdatedBy()
        );
    }
}
