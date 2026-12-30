package com.valeerp.outbox;

/** Tipos de evento compartidos entre comercial e inventario. */
public final class IntegrationEvents {

    public static final String SOURCE_SALES = "SALES";
    public static final String SOURCE_POS = "POS";

    public static final String STOCK_ISSUE = "stock.issue";
    public static final String STOCK_RESTOCK = "stock.restock";
    public static final String STOCK_REVERSE = "stock.reverse";

    public static final String PURCHASE_POSTED = "purchase.posted";
    public static final String PURCHASE_CANCELLED = "purchase.cancelled";
    public static final String PURCHASE_PAID = "purchase.paid";

    public static final String COGS_RECORDED = "cogs.recorded";
    public static final String COGS_RETURNED = "cogs.returned";
    public static final String COGS_CANCELLED = "cogs.cancelled";

    /** Entregado a identidad. */
    public static final String NOTIFICATION = "notification.requested";

    private IntegrationEvents() {
    }
}
