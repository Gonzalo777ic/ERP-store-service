package com.valeerp.partner;

import com.valeerp.kernel.Money;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Estado plano de un partner para comparar cambios. */
final class PartnerSnapshot {

    private PartnerSnapshot() {
    }

    static Map<String, String> of(Partner partner, PartnerCustomerProfile profile) {
        Map<String, String> values = new LinkedHashMap<>();
        put(values, "partnerType", partner.getPartnerType());
        put(values, "name", partner.getName());
        put(values, "tradeName", partner.getTradeName());
        put(values, "documentType", partner.getDocumentType());
        put(values, "documentNumber", partner.getDocumentNumber());
        put(values, "email", partner.getEmail());
        put(values, "phone", partner.getPhone());
        put(values, "categoryId", partner.getCategory() == null ? null : partner.getCategory().getId());
        put(values, "priceListId", partner.getPriceListRef() == null ? null : partner.getPriceListRef().getId());
        put(values, "paymentTermId", partner.getPaymentTerm() == null ? null : partner.getPaymentTerm().getId());
        Money limit = partner.creditLimit();
        put(values, "creditLimit", limit == null ? null : limit.amount().toPlainString() + " " + limit.currency());
        put(values, "addresses", join(partner.activeAddresses(), a -> parts(a.getKind(), a.getLine(), a.getCity(),
                a.getRegion(), a.getPostalCode(), a.getCountry())));
        put(values, "contacts", join(partner.activeContacts(), c -> parts(c.getFullName(), c.getEmail(),
                c.getPhone(), c.getRoleLabel())));
        put(values, "tags", join(partner.activeTags(), PartnerTag::getLabel));
        put(values, "bankAccounts", join(partner.activeBankAccounts(), b -> parts(b.getBankName(),
                b.getAccountNumber(), b.getCci(), b.getCurrencyCode(), b.getHolderName(), b.getPurpose())));
        if (profile != null) {
            put(values, "documentKind", profile.getDocumentKind());
            put(values, "alternateDocument", profile.getAlternateDocument());
            put(values, "countryCode", profile.getCountryCode());
            put(values, "paternalSurname", profile.getPaternalSurname());
            put(values, "maternalSurname", profile.getMaternalSurname());
            put(values, "salespersonUserId", profile.getSalespersonUserId());
            put(values, "salespersonName", profile.getSalespersonName());
            put(values, "sectorId", profile.getSectorId());
            put(values, "subsectorId", profile.getSubsectorId());
            put(values, "orderKind", profile.getOrderKind());
            put(values, "code", profile.getCode());
            put(values, "currencyCode", profile.getCurrencyCode());
            put(values, "commerceMethod", profile.getCommerceMethod());
            put(values, "streetType", profile.getStreetType());
            put(values, "streetName", profile.getStreetName());
            put(values, "streetNumber", profile.getStreetNumber());
            put(values, "apartment", profile.getApartment());
            put(values, "district", profile.getDistrict());
            put(values, "observations", profile.getObservations());
        }
        put(values, "retired", partner.isRetired() ? "true" : null);
        return values;
    }

    private static void put(Map<String, String> values, String field, Object value) {
        if (value != null && !value.toString().isBlank()) {
            values.put(field, value instanceof Enum<?> e ? e.name() : value.toString());
        }
    }

    private static <T> String join(List<T> items, Function<T, String> render) {
        return items.stream().map(render).filter(Objects::nonNull).sorted().collect(Collectors.joining(" | "));
    }

    private static String parts(Object... parts) {
        return Stream.of(parts).filter(Objects::nonNull).map(Object::toString).filter(s -> !s.isBlank())
                .collect(Collectors.joining(", "));
    }
}
