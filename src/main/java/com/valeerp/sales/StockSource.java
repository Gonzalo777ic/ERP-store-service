package com.valeerp.sales;

/** Indica si un documento que reservó stock quedó confirmado. */
public interface StockSource {

    String referenceService();

    boolean isCommitted(Long referenceId);
}
