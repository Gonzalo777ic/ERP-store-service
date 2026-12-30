package com.valeerp.sales;

/** Registra una venta a pedido de otro contexto. */
public interface SaleRegistrar {

    Long register(RegisterSale request);
}
