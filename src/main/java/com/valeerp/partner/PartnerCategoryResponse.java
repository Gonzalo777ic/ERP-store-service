package com.valeerp.partner;

public record PartnerCategoryResponse(Long id, String code, String name, String description,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static PartnerCategoryResponse from(PartnerCategory category) {
        return new PartnerCategoryResponse(
                category.getId(),
                category.getCode(),
                category.getName(),
                category.getDescription(),
                category.getCreatedAt(), category.getCreatedBy(), category.getUpdatedAt(), category.getUpdatedBy()
        );
    }
}
