package com.valeerp.sales;

import com.valeerp.store.service.model.TaxRate;

import java.math.BigDecimal;

public record TaxRateResponse(Long id, String name, String kind, BigDecimal rate,
        java.time.Instant createdAt, String createdBy, java.time.Instant updatedAt, String updatedBy) {

    public static TaxRateResponse from(TaxRate taxRate) {
        return new TaxRateResponse(
                taxRate.getId(),
                taxRate.getName(),
                taxRate.getKind().name(),
                taxRate.getRate(),
                taxRate.getCreatedAt(), taxRate.getCreatedBy(), taxRate.getUpdatedAt(), taxRate.getUpdatedBy()
        );
    }
}
