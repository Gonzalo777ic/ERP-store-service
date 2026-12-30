package com.valeerp.customer;

import com.valeerp.partner.Partner;

/** Fuente de clientes heredados que se unifica en Partner. */
public interface LegacyCustomerSource {

    int migrate();

    void refresh(Partner partner);
}
