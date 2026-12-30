package com.valeerp.sales;

import com.valeerp.kernel.Money;

import java.time.LocalDate;

/** Hecho publicado cuando una venta queda confirmada. */
public record SaleConfirmed(Long saleId, String saleType, LocalDate saleDate, Money total, Money tax, Money base) {
}
