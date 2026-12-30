package com.valeerp.partner;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Extensión comercial de un Partner cliente. Se da de baja junto con su Partner. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "partner_customer_profiles")
public class PartnerCustomerProfile extends CompanyOwnedRecord {

    @Id
    @Column(name = "partner_id")
    private Long partnerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_kind", nullable = false, length = 24)
    private CustomerDocumentKind documentKind;

    /** Documento sin equivalente en el catálogo de Partner. */
    @Column(name = "alternate_document", length = PartnerCustomerPolicy.DOCUMENT_LENGTH)
    private String alternateDocument;

    @Column(name = "country_code", nullable = false, length = 3)
    private String countryCode;

    @Column(name = "paternal_surname", length = 80)
    private String paternalSurname;

    @Column(name = "maternal_surname", length = 80)
    private String maternalSurname;

    @Column(name = "salesperson_user_id")
    private Long salespersonUserId;

    @Column(name = "salesperson_name", length = 120)
    private String salespersonName;

    @Column(name = "sector_id", nullable = false)
    private Long sectorId;

    @Column(name = "subsector_id", nullable = false)
    private Long subsectorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_kind", nullable = false, length = 16)
    private CustomerOrderKind orderKind;

    @Column(length = 40)
    private String code;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "commerce_method", nullable = false, length = 32)
    private CustomerCommerceMethod commerceMethod;

    @Column(name = "street_type", nullable = false, length = 24)
    private String streetType;

    @Column(name = "street_name", nullable = false, length = 160)
    private String streetName;

    @Column(name = "street_number", nullable = false, length = 40)
    private String streetNumber;

    @Column(length = 40)
    private String apartment;

    @Column(nullable = false, length = 120)
    private String district;

    @Column(length = 500)
    private String observations;

    /** Referencias heredadas que no existían en los catálogos de Partner al migrar. */
    @Column(name = "legacy_price_list_id")
    private Long legacyPriceListId;

    @Column(name = "legacy_payment_term_id")
    private Long legacyPaymentTermId;

    protected PartnerCustomerProfile() {
    }

    static PartnerCustomerProfile of(Long partnerId) {
        PartnerCustomerProfile profile = new PartnerCustomerProfile();
        profile.partnerId = partnerId;
        return profile;
    }

    void apply(PartnerCustomerData data, CustomerDocumentKind kind, String documentNumber) {
        apply(data, kind, documentNumber, true);
    }

    void apply(PartnerCustomerData data, CustomerDocumentKind kind, String documentNumber, boolean strict) {
        this.countryCode = required(data.countryCode(), "El país es obligatorio").toUpperCase(Locale.ROOT);
        this.documentKind = kind;
        this.alternateDocument = kind.documentType() == null ? documentNumber : null;
        this.paternalSurname = optional(data.paternalSurname());
        this.maternalSurname = optional(data.maternalSurname());
        if (strict && kind.naturalPerson() && (paternalSurname == null || maternalSurname == null)) {
            throw new DomainException("RUC 10 / persona natural exige apellido paterno y materno");
        }
        this.salespersonUserId = data.salespersonUserId();
        this.salespersonName = optional(data.salespersonName());
        this.sectorId = requiredId(data.sectorId(), "El sector es obligatorio");
        this.subsectorId = requiredId(data.subsectorId(), "El subsector es obligatorio");
        this.orderKind = CustomerOrderKind.require(data.orderType());
        this.code = optional(data.code());
        this.currencyCode = required(data.currencyCode(), "La moneda es obligatoria").toUpperCase(Locale.ROOT);
        this.commerceMethod = CustomerCommerceMethod.require(data.commerceMethod());
        this.streetType = required(data.streetType(), "El tipo de vía es obligatorio");
        this.streetName = required(data.streetName(), "El nombre de calle/avenida es obligatorio");
        this.streetNumber = required(data.streetNumber(), "El número es obligatorio");
        this.apartment = optional(data.apartment());
        this.district = required(data.district(), "El distrito es obligatorio");
        this.observations = optional(data.observations());
        this.legacyPriceListId = null;
        this.legacyPaymentTermId = null;
    }

    void keepLegacyRefs(Long priceListId, Long paymentTermId) {
        this.legacyPriceListId = priceListId;
        this.legacyPaymentTermId = paymentTermId;
    }

    public String addressLine() {
        return Stream.of(streetType, streetName, streetNumber, apartment, district)
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(" "));
    }

    private static String required(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainException(message);
        }
        return value.trim();
    }

    private static Long requiredId(Long value, String message) {
        if (value == null) {
            throw new DomainException(message);
        }
        return value;
    }

    private static String optional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Long getPartnerId() { return partnerId; }
    public CustomerDocumentKind getDocumentKind() { return documentKind; }
    public String getAlternateDocument() { return alternateDocument; }
    public String getCountryCode() { return countryCode; }
    public String getPaternalSurname() { return paternalSurname; }
    public String getMaternalSurname() { return maternalSurname; }
    public Long getSalespersonUserId() { return salespersonUserId; }
    public String getSalespersonName() { return salespersonName; }
    public Long getSectorId() { return sectorId; }
    public Long getSubsectorId() { return subsectorId; }
    public CustomerOrderKind getOrderKind() { return orderKind; }
    public String getCode() { return code; }
    public String getCurrencyCode() { return currencyCode; }
    public CustomerCommerceMethod getCommerceMethod() { return commerceMethod; }
    public String getStreetType() { return streetType; }
    public String getStreetName() { return streetName; }
    public String getStreetNumber() { return streetNumber; }
    public String getApartment() { return apartment; }
    public String getDistrict() { return district; }
    public String getObservations() { return observations; }
    public Long getLegacyPriceListId() { return legacyPriceListId; }
    public Long getLegacyPaymentTermId() { return legacyPaymentTermId; }

    @Override
    public Long getId() {
        return partnerId;
    }
}
