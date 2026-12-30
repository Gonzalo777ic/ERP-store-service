package com.valeerp.sales;

import com.valeerp.kernel.Money;

/** Puerto hacia Cobranza: saldo pendiente de un Partner cliente. */
public interface OutstandingReceivables {

    Money outstandingFor(Long partnerId, String currency);
}
