package com.valeerp.payable;

import com.valeerp.kernel.Money;

import java.time.LocalDate;

/** Puerto hacia las facturas de proveedor que posee contabilidad. */
public interface SupplierInvoices {

    record SupplierInvoice(Long id, Long companyId, Long partnerId, String documentNumber, LocalDate issueDate,
                           LocalDate dueDate, Money total, boolean vendor) {
    }

    SupplierInvoice require(Long id);

    /** Anula la factura y devuelve el asiento de reverso, si existe. */
    Long voidByReversal(Long id);
}
