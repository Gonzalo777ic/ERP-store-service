package com.valeerp.sales;

import com.valeerp.kernel.Currency;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.util.List;

/**
 * Política de dominio del contexto Ventas.
 * Tasas fiscales viven en el catálogo persistido ({@code TaxRate}); nunca un literal 1.18 / 0.18.
 */
public final class SalesPolicy {

    public static final Currency DEFAULT_CURRENCY = Currency.PEN;

    /** Código/nombre de búsqueda del impuesto vigente en el catálogo fiscal local. */
    public static final String DEFAULT_TAX_CATALOG_CODE = "IGV";

    public static final String SALE_ORDER_DOCUMENT_SERIES = "SO";

    public static final int DEFAULT_QUOTATION_VALIDITY_DAYS = 15;

    /** Compatibilidad con promociones legacy del flujo Sale POS/tienda. */
    public static final String PROMOTION_PERCENT = "PORCENTAJE";
    public static final String PROMOTION_FIXED = "MONTO_FIJO";
    public static final String PROMOTION_THREE_FOR_TWO = "TRES_POR_DOS";
    public static final String PROMOTION_TWO_FOR_ONE = "DOS_POR_UNO";

    public static final BigDecimal PERCENT_BASE = BigDecimal.valueOf(100);

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Lima");

    public static final String ADMIN_ROLE = "ROLE_ADMIN";
    public static final List<String> SALES_ROLES = List.of(ADMIN_ROLE, "ROLE_SELLER", "ROLE_VENDOR");

    /** Tope de descuento manual cuando un rol no tiene límite configurado. */
    public static final BigDecimal DEFAULT_MAX_DISCOUNT_PERCENT = BigDecimal.ZERO;
    public static final BigDecimal DEFAULT_ADMIN_MAX_DISCOUNT_PERCENT = PERCENT_BASE;

    public static final String EXPIRED_STATUS = "EXPIRED";

    private SalesPolicy() {
    }
}
