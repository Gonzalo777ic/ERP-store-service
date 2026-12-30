package com.valeerp.partner;

public record PaymentTermResponse(Long id, String code, String name, int daysDue, String description,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static PaymentTermResponse from(PaymentTerm term) {
        return new PaymentTermResponse(
                term.getId(),
                term.getCode(),
                term.getName(),
                term.getDaysDue(),
                term.getDescription(),
                term.getCreatedAt(), term.getCreatedBy(), term.getUpdatedAt(), term.getUpdatedBy()
        );
    }
}
