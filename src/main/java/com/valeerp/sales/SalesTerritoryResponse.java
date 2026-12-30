package com.valeerp.sales;

public record SalesTerritoryResponse(Long id, String code, String name, String region, String description,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static SalesTerritoryResponse from(SalesTerritory territory) {
        return new SalesTerritoryResponse(
                territory.getId(), territory.getCode(), territory.getName(),
                territory.getRegion(), territory.getDescription(),
                territory.getCreatedAt(), territory.getCreatedBy(), territory.getUpdatedAt(), territory.getUpdatedBy());
    }
}
