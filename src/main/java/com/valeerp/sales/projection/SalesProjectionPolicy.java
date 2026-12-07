package com.valeerp.sales.projection;

/**
 * Política de proyección de ventas para MRP / reposición.
 * Un solo lugar; no hardcodear meses en controladores ni UI.
 */
public final class SalesProjectionPolicy {

    /** Ventana histórica usada para proyectar el consumo del siguiente periodo. */
    public static final int LOOKBACK_MONTHS = 3;

    private SalesProjectionPolicy() {
    }
}
