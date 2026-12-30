package com.valeerp.kernel;

/** Rutas existentes del ERP a las que apuntan búsquedas, notificaciones y tableros. */
public final class ErpLinks {

    public static final String SALES_REGISTRY = "/sales/registry";
    public static final String INVOICES = "/contabilidad/facturas";
    public static final String PAYABLES = "/contabilidad/cxc-cxp";

    private ErpLinks() {
    }

    public static String customer(Long partnerId) {
        return "/sales/clients/" + partnerId;
    }

    public static String quotation(Long id) {
        return "/sales/quotations/" + id;
    }

    public static String saleOrder(Long id) {
        return "/sales/orders/" + id;
    }

    public static String receivable(Long id) {
        return "/collections/" + id;
    }

    public static String opportunity(Long id) {
        return "/crm/opportunities/" + id;
    }

    public static String ticket(Long id) {
        return "/helpdesk/tickets/" + id;
    }

    public static String project(Long id) {
        return "/projects/" + id;
    }
}
