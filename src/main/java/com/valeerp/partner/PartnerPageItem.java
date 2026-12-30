package com.valeerp.partner;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** Fila del listado paginado: los datos del Partner más los de su ficha de cliente. */
public record PartnerPageItem(
        @JsonUnwrapped PartnerResponse partner,
        Long salespersonUserId,
        String salespersonName,
        String orderType,
        boolean profileComplete
) {

    public static PartnerPageItem of(Partner partner, PartnerCustomerProfile profile) {
        PartnerResponse response = PartnerResponse.from(partner);
        if (profile == null) {
            return new PartnerPageItem(response, null, null, null, false);
        }
        return new PartnerPageItem(response, profile.getSalespersonUserId(), profile.getSalespersonName(),
                profile.getOrderKind() == null ? null : profile.getOrderKind().name(), true);
    }
}
