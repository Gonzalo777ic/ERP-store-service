package com.valeerp.store.service.controller;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.math.BigDecimal;


@Data
@NoArgsConstructor
@AllArgsConstructor
public class SaleDetailPayload {
    private Long productId;
    private BigDecimal unitPrice;
    private Integer quantity;

    private BigDecimal subtotal;
    private Long taxRateId;
    private Long promotionId;
}