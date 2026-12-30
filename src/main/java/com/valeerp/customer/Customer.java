package com.valeerp.customer;

import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.Actor;
import com.valeerp.kernel.company.CompanyOwnedMaster;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Proyección de lectura de un Partner cliente. Conserva el id usado por ventas,
 * pedidos y cobranza; solo se actualiza desde {@link CustomerProjection}.
 */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "customers")
public class Customer extends CompanyOwnedMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "partner_id")
    private Long partnerId;

    @Column(name = "auth0_id", unique = true)
    private String auth0Id;

    private String email;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "document_type")
    private String documentType;

    @Column(name = "document_number")
    private String documentNumber;

    private String phone;
    @Column(length = com.valeerp.partner.PartnerCustomerPolicy.ADDRESS_LENGTH)
    private String address;

    public Long getPartnerId() {
        return partnerId;
    }

    public Long getId() {
        return id;
    }

    public String getAuth0Id() {
        return auth0Id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getDocumentType() {
        return documentType;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    void link(Long partnerId) {
        this.partnerId = partnerId;
    }

    void project(Long partnerId, String auth0Id, String email, String fullName, String documentType,
                 String documentNumber, String phone, String address) {
        this.partnerId = partnerId;
        this.auth0Id = auth0Id;
        this.email = email;
        this.fullName = fullName;
        this.documentType = documentType;
        this.documentNumber = documentNumber;
        this.phone = phone;
        this.address = address;
    }

    void archive(Actor actor, Instant when) {
        retire(actor, when);
    }
}
