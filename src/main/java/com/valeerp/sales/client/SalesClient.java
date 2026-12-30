package com.valeerp.sales.client;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Actor;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import com.valeerp.partner.PartnerCustomerData;
import com.valeerp.partner.PartnerCustomerPolicy;
import com.valeerp.partner.PartnerCustomerView;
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
 * Proyección de lectura de la ficha comercial de un Partner cliente.
 * Conserva el id usado por la API heredada y por manufactura.
 */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "sales_clients")
public class SalesClient extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "partner_id")
    private Long partnerId;

    @Column(name = "country_code", nullable = false, length = 3)
    private String countryCode;

    @Column(name = "document_kind", nullable = false, length = 24)
    private String documentKind;

    @Column(name = "document_number", nullable = false, length = PartnerCustomerPolicy.DOCUMENT_LENGTH)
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

    @Column(length = PartnerCustomerPolicy.EMAIL_LENGTH)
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

    void link(Long partnerId) {
        this.partnerId = partnerId;
    }

    void project(PartnerCustomerView view) {
        this.partnerId = view.id();
        this.countryCode = view.countryCode();
        this.documentKind = view.documentKind();
        this.documentNumber = view.documentNumber();
        this.legalName = view.legalName();
        this.tradeName = view.tradeName();
        this.paternalSurname = view.paternalSurname();
        this.maternalSurname = view.maternalSurname();
        this.salespersonUserId = view.salespersonUserId();
        this.salespersonName = view.salespersonName();
        this.sectorId = view.sectorId();
        this.subsectorId = view.subsectorId();
        this.priceListId = view.priceListId();
        this.orderType = ClientOrderType.require(view.orderType());
        this.email = view.email();
        this.code = view.code();
        this.currencyCode = view.currencyCode();
        this.paymentTermId = view.paymentTermId();
        this.commerceMethod = ClientCommerceMethod.require(view.commerceMethod());
        this.streetType = view.streetType();
        this.streetName = view.streetName();
        this.streetNumber = view.streetNumber();
        this.apartment = view.apartment();
        this.district = view.district();
        this.observations = view.observations();
    }

    void archive(String actor, Instant when) {
        retire(Actor.of(actor), when);
    }

    PartnerCustomerData toData() {
        return new PartnerCustomerData(countryCode, documentKind, documentNumber, legalName, tradeName,
                paternalSurname, maternalSurname, salespersonUserId, salespersonName, sectorId, subsectorId,
                priceListId, orderType.name(), email, code, currencyCode, paymentTermId, commerceMethod.name(),
                streetType, streetName, streetNumber, apartment, district, observations);
    }

    public Long getPartnerId() {
        return partnerId;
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
