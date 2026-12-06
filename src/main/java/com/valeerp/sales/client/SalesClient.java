package com.valeerp.sales.client;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Maestro comercial de cliente (ventas). Baja lógica; sin delete físico.
 */
@Entity
@Table(name = "sales_clients")
public class SalesClient extends SoftDeletable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "country_code", nullable = false, length = 3)
    private String countryCode;

    @Column(name = "document_kind", nullable = false, length = 24)
    private String documentKind;

    @Column(name = "document_number", nullable = false, length = 32)
    private String documentNumber;

    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @Column(name = "trade_name", length = 200)
    private String tradeName;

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

    @Column(name = "price_list_id", nullable = false)
    private Long priceListId;

    @Enumerated(EnumType.STRING)
    @Column(name = "order_type", nullable = false, length = 16)
    private ClientOrderType orderType;

    @Column(length = 180)
    private String email;

    @Column(length = 40)
    private String code;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "payment_term_id", nullable = false)
    private Long paymentTermId;

    @Enumerated(EnumType.STRING)
    @Column(name = "commerce_method", nullable = false, length = 32)
    private ClientCommerceMethod commerceMethod;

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

    protected SalesClient() {
    }

    public static SalesClient register(SalesClientWrite write) {
        SalesClient client = new SalesClient();
        client.apply(write);
        return client;
    }

    public void rewrite(SalesClientWrite write) {
        apply(write);
    }

    public void archive(Instant when) {
        retire(Actors.currentActor(), when);
    }

    private void apply(SalesClientWrite write) {
        requireText(write.countryCode(), "El país es obligatorio");
        requireText(write.documentKind(), "El tipo de documento es obligatorio");
        requireText(write.documentNumber(), "El número de documento es obligatorio");
        requireText(write.legalName(), "El nombre / razón social es obligatorio");
        if (write.sectorId() == null) {
            throw new DomainException("El sector es obligatorio");
        }
        if (write.subsectorId() == null) {
            throw new DomainException("El subsector es obligatorio");
        }
        if (write.priceListId() == null) {
            throw new DomainException("La lista de precios es obligatoria");
        }
        if (write.paymentTermId() == null) {
            throw new DomainException("La forma de pago es obligatoria");
        }
        requireText(write.streetType(), "El tipo de vía es obligatorio");
        requireText(write.streetName(), "El nombre de calle/avenida es obligatorio");
        requireText(write.streetNumber(), "El número es obligatorio");
        requireText(write.district(), "El distrito es obligatorio");
        requireText(write.currencyCode(), "La moneda es obligatoria");

        this.countryCode = write.countryCode().trim().toUpperCase();
        this.documentKind = write.documentKind().trim().toUpperCase();
        this.documentNumber = write.documentNumber().trim();
        this.legalName = write.legalName().trim();
        this.tradeName = blankToNull(write.tradeName());
        this.paternalSurname = blankToNull(write.paternalSurname());
        this.maternalSurname = blankToNull(write.maternalSurname());
        if (isNaturalPerson(this.documentKind)
                && (this.paternalSurname == null || this.maternalSurname == null)) {
            throw new DomainException("RUC 10 / persona natural exige apellido paterno y materno");
        }
        this.salespersonUserId = write.salespersonUserId();
        this.salespersonName = blankToNull(write.salespersonName());
        this.sectorId = write.sectorId();
        this.subsectorId = write.subsectorId();
        this.priceListId = write.priceListId();
        this.orderType = ClientOrderType.require(write.orderType());
        this.email = blankToNull(write.email());
        this.code = blankToNull(write.code());
        this.currencyCode = write.currencyCode().trim().toUpperCase();
        this.paymentTermId = write.paymentTermId();
        this.commerceMethod = ClientCommerceMethod.require(write.commerceMethod());
        this.streetType = write.streetType().trim();
        this.streetName = write.streetName().trim();
        this.streetNumber = write.streetNumber().trim();
        this.apartment = blankToNull(write.apartment());
        this.district = write.district().trim();
        this.observations = blankToNull(write.observations());
    }

    private static boolean isNaturalPerson(String documentKind) {
        return "RUC_10".equals(documentKind) || "DNI".equals(documentKind);
    }

    private static void requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DomainException(message);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public Long getId() {
        return id;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public String getDocumentKind() {
        return documentKind;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public String getLegalName() {
        return legalName;
    }

    public String getTradeName() {
        return tradeName;
    }

    public String getPaternalSurname() {
        return paternalSurname;
    }

    public String getMaternalSurname() {
        return maternalSurname;
    }

    public Long getSalespersonUserId() {
        return salespersonUserId;
    }

    public String getSalespersonName() {
        return salespersonName;
    }

    public Long getSectorId() {
        return sectorId;
    }

    public Long getSubsectorId() {
        return subsectorId;
    }

    public Long getPriceListId() {
        return priceListId;
    }

    public ClientOrderType getOrderType() {
        return orderType;
    }

    public String getEmail() {
        return email;
    }

    public String getCode() {
        return code;
    }

    public String getCurrencyCode() {
        return currencyCode;
    }

    public Long getPaymentTermId() {
        return paymentTermId;
    }

    public ClientCommerceMethod getCommerceMethod() {
        return commerceMethod;
    }

    public String getStreetType() {
        return streetType;
    }

    public String getStreetName() {
        return streetName;
    }

    public String getStreetNumber() {
        return streetNumber;
    }

    public String getApartment() {
        return apartment;
    }

    public String getDistrict() {
        return district;
    }

    public String getObservations() {
        return observations;
    }
}
